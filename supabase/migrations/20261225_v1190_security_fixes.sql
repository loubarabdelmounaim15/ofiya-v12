-- =============================================================================
-- OFIYA v1.19.0 (versionCode 21) — SECURITY & SCHEMA FIXES MIGRATION
-- Target project: knmbcwufwrbholirzlxa
-- Fixes:
--   DEF-02: Split public config (landing_base_url only) from admin-only private config
--           (payment_iban strictly admin-only RLS via public.app_admin_config).
--   DEF-04: Allow authenticated client <-> craftsman role switching while keeping
--           admin escalation and is_seed strictly blocked.
--   DEF-10: Deterministic 550m-950m coordinate fuzzing so public approx_lat/lng
--           always differ from exact lat/lng and exact coordinates are never exposed.
--   DEF-12: Single canonical anon-safe public_catalog view; drop duplicate
--           craftsmen_public_catalog view and exclude sensitive/internal columns.
--   DEF-13: Remove any stored plaintext completion_code values (keep hashed RPCs).
-- NOTE: Prepared migration file ONLY — apply manually in Supabase SQL Editor.
--       Safe & idempotent. Never prints or sets any IBAN value.
-- =============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- -----------------------------------------------------------------------------
-- 1. DEF-02: Lock down public.app_config & create admin-only public.app_admin_config
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.app_config (
    key text PRIMARY KEY,
    value text NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT now()
);
ALTER TABLE public.app_config ENABLE ROW LEVEL SECURITY;

-- Remove overly permissive policy introduced in v1.17.0
DROP POLICY IF EXISTS "Allow public read app_config" ON public.app_config;
DROP POLICY IF EXISTS "app_config_select_landing_or_admin" ON public.app_config;
CREATE POLICY "app_config_select_landing_or_admin"
    ON public.app_config FOR SELECT
    TO anon, authenticated
    USING (key = 'landing_base_url' OR public.is_admin());

DROP POLICY IF EXISTS "Allow admin modify app_config" ON public.app_config;
DROP POLICY IF EXISTS "app_config_admin_all" ON public.app_config;
CREATE POLICY "app_config_admin_all"
    ON public.app_config FOR ALL
    TO authenticated
    USING (public.is_admin())
    WITH CHECK (public.is_admin());

-- Private admin-only config table (stores payment_iban when owner enters it later)
CREATE TABLE IF NOT EXISTS public.app_admin_config (
    key text PRIMARY KEY,
    value text NOT NULL DEFAULT '',
    updated_at timestamptz NOT NULL DEFAULT now(),
    updated_by uuid NULL REFERENCES auth.users(id) ON DELETE SET NULL
);
ALTER TABLE public.app_admin_config ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.app_admin_config FROM anon;
DROP POLICY IF EXISTS "app_admin_config_admin_only" ON public.app_admin_config;
CREATE POLICY "app_admin_config_admin_only"
    ON public.app_admin_config FOR ALL
    TO authenticated
    USING (public.is_admin())
    WITH CHECK (public.is_admin());

-- Move any existing iban/payment_iban key out of public app_config into app_admin_config
INSERT INTO public.app_admin_config (key, value, updated_at)
SELECT 'payment_iban', COALESCE(value, ''), now()
  FROM public.app_config
 WHERE lower(key) IN ('payment_iban', 'iban')
LIMIT 1
ON CONFLICT (key) DO NOTHING;

-- Guarantee empty blank placeholder exists in admin-only table
INSERT INTO public.app_admin_config (key, value)
VALUES ('payment_iban', '')
ON CONFLICT (key) DO NOTHING;

-- Delete iban keys from public app_config so anon can never see them
DELETE FROM public.app_config WHERE lower(key) IN ('payment_iban', 'iban');

-- Safe public read-only view exposing ONLY landing_base_url
CREATE OR REPLACE VIEW public.public_app_config AS
SELECT key, value, updated_at
  FROM public.app_config
 WHERE key = 'landing_base_url';

GRANT SELECT ON public.public_app_config TO anon, authenticated;

-- -----------------------------------------------------------------------------
-- 2. DEF-04: Allow client <-> craftsman switching while blocking admin escalation
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.prevent_profile_self_promotion()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF auth.role() = 'service_role' OR public.is_admin() THEN
        RETURN NEW;
    END IF;

    IF TG_OP = 'INSERT' THEN
        IF lower(COALESCE(NEW.role, 'client')) NOT IN ('client', 'craftsman') THEN
            NEW.role := 'client';
        END IF;
        NEW.is_seed := false;
    ELSIF TG_OP = 'UPDATE' THEN
        -- Never allow non-admin to modify an existing admin row or escalate to admin
        IF lower(COALESCE(OLD.role, 'client')) = 'admin' THEN
            NEW.role := OLD.role;
        ELSIF lower(COALESCE(NEW.role, OLD.role)) IN ('client', 'craftsman') THEN
            NEW.role := lower(NEW.role);
        ELSE
            NEW.role := OLD.role;
        END IF;
        NEW.is_seed := OLD.is_seed;
    END IF;

    RETURN NEW;
END;
$$;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'profiles') THEN
        DROP TRIGGER IF EXISTS trg_prevent_profile_self_promotion ON public.profiles;
        CREATE TRIGGER trg_prevent_profile_self_promotion
            BEFORE INSERT OR UPDATE ON public.profiles
            FOR EACH ROW EXECUTE FUNCTION public.prevent_profile_self_promotion();
    END IF;
END $$;

-- -----------------------------------------------------------------------------
-- 3. DEF-10: Deterministic 550m-950m location fuzzing (never expose exact lat/lng)
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.ofiya_fuzz_lat(
    p_seed_id text,
    p_lat double precision
)
RETURNS double precision
LANGUAGE plpgsql
IMMUTABLE
AS $$
DECLARE
    v_hash bytea;
    v_angle double precision;
    v_dist double precision;
BEGIN
    IF p_lat IS NULL THEN
        RETURN NULL;
    END IF;
    v_hash := digest('ofiya_fuzz:' || COALESCE(btrim(p_seed_id), ''), 'sha256');
    v_angle := ((get_byte(v_hash, 0) * 256 + get_byte(v_hash, 1))::double precision / 65535.0) * 2.0 * pi();
    v_dist := 550.0 + ((get_byte(v_hash, 2) * 256 + get_byte(v_hash, 3))::double precision / 65535.0) * 400.0;
    RETURN p_lat + (v_dist * cos(v_angle)) / 111320.0;
END;
$$;

CREATE OR REPLACE FUNCTION public.ofiya_fuzz_lng(
    p_seed_id text,
    p_lat double precision,
    p_lng double precision
)
RETURNS double precision
LANGUAGE plpgsql
IMMUTABLE
AS $$
DECLARE
    v_hash bytea;
    v_angle double precision;
    v_dist double precision;
    v_cos_lat double precision;
BEGIN
    IF p_lat IS NULL OR p_lng IS NULL THEN
        RETURN p_lng;
    END IF;
    v_hash := digest('ofiya_fuzz:' || COALESCE(btrim(p_seed_id), ''), 'sha256');
    v_angle := ((get_byte(v_hash, 0) * 256 + get_byte(v_hash, 1))::double precision / 65535.0) * 2.0 * pi();
    v_dist := 550.0 + ((get_byte(v_hash, 2) * 256 + get_byte(v_hash, 3))::double precision / 65535.0) * 400.0;
    v_cos_lat := GREATEST(0.1, cos(radians(p_lat)));
    RETURN p_lng + (v_dist * sin(v_angle)) / (111320.0 * v_cos_lat);
END;
$$;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'professionals') THEN
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS approx_lat double precision NULL;
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS approx_lng double precision NULL;
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS approx_area_label text NULL;
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS before_photo_url text NULL;
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS after_photo_url text NULL;
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS is_verified boolean DEFAULT false;

        -- Ensure approx_lat/approx_lng always differ from exact lat/lng by 550m-950m
        UPDATE public.professionals
           SET approx_lat = public.ofiya_fuzz_lat(id::text, lat::double precision),
               approx_lng = public.ofiya_fuzz_lng(id::text, lat::double precision, lng::double precision)
         WHERE lat IS NOT NULL
           AND lng IS NOT NULL
           AND (approx_lat IS NULL OR approx_lng IS NULL OR approx_lat = lat::double precision OR approx_lng = lng::double precision);
    END IF;
END $$;

-- -----------------------------------------------------------------------------
-- 4. DEF-12: Single canonical anon-safe public_catalog view (drop duplicate)
-- -----------------------------------------------------------------------------
DROP VIEW IF EXISTS public.craftsmen_public_catalog;

CREATE OR REPLACE VIEW public.public_catalog AS
SELECT
    p.id,
    p.full_name,
    p.trade,
    p.city,
    p.neighbourhood,
    p.bio_es,
    p.bio_ca,
    p.bio_en,
    p.bio_fr,
    p.years_experience,
    p.rating,
    p.reviews_count,
    p.price_range,
    p.hourly_rate_eur,
    p.availability,
    p.service_radius_km,
    p.languages_spoken,
    CASE
        WHEN p.approx_lat IS NOT NULL AND (p.lat IS NULL OR p.approx_lat <> p.lat::double precision)
            THEN p.approx_lat
        ELSE public.ofiya_fuzz_lat(p.id::text, p.lat::double precision)
    END AS approx_lat,
    CASE
        WHEN p.approx_lng IS NOT NULL AND (p.lng IS NULL OR p.approx_lng <> p.lng::double precision)
            THEN p.approx_lng
        ELSE public.ofiya_fuzz_lng(p.id::text, p.lat::double precision, p.lng::double precision)
    END AS approx_lng,
    COALESCE(NULLIF(btrim(p.approx_area_label), ''), NULLIF(btrim(p.neighbourhood), ''), p.city) AS approx_area_label,
    p.avatar_url,
    p.before_photo_url,
    p.after_photo_url,
    p.portfolio_urls,
    COALESCE(p.is_verified, false) AS is_verified
FROM public.professionals p
WHERE COALESCE(p.is_approved, false) = true;

GRANT SELECT ON public.public_catalog TO anon, authenticated;

-- -----------------------------------------------------------------------------
-- 5. DEF-13: Scrub any legacy plaintext completion_code values
-- -----------------------------------------------------------------------------
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
         WHERE table_schema = 'public' AND table_name = 'job_requests' AND column_name = 'completion_code'
    ) THEN
        UPDATE public.job_requests SET completion_code = NULL WHERE completion_code IS NOT NULL;
    END IF;
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
         WHERE table_schema = 'public' AND table_name = 'service_requests' AND column_name = 'completion_code'
    ) AND EXISTS (
        SELECT 1 FROM information_schema.tables
         WHERE table_schema = 'public' AND table_name = 'service_requests' AND table_type = 'BASE TABLE'
    ) THEN
        UPDATE public.service_requests SET completion_code = NULL WHERE completion_code IS NOT NULL;
    END IF;
END $$;
