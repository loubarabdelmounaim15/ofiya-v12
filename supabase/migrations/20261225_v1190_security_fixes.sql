-- =============================================================================
-- OFIYA v1.19.0 (versionCode 21) — SECURITY & SCHEMA FIXES MIGRATION (LIVE-SAFE)
-- Target project: knmbcwufwrbholirzlxa
-- Fixes:
--   DEF-02: Split public config (landing_base_url only) from admin-only private config
--           (payment_beneficiary, payment_iban, payment_bic, payment_bank strictly
--           admin-only RLS via public.app_admin_config) + SECURITY DEFINER RPC
--           public.get_payment_details() restricted to authenticated craftsman/admin.
--   DEF-04: Allow authenticated client <-> craftsman role switching while keeping
--           admin escalation and is_seed strictly blocked.
--   DEF-10: Deterministic 550m-950m coordinate fuzzing on REAL live columns:
--           - public.professionals: approx_lat / approx_lng vs exact_lat / exact_lng
--           - public.craftsmen (if present): approx_lat / approx_lng vs latitude / longitude
--   DEF-12: Drop duplicate public.craftsmen_public_catalog view ONLY.
--           DO NOT drop/recreate existing safe public.public_catalog view (it already
--           joins craftsmen c JOIN professionals p ON p.id = c.id JOIN cities and
--           exposes approx_lat / approx_lng without exact coordinates).
--   DEF-13: Remove any stored plaintext completion_code values (keep hashed RPCs).
-- NOTE: Prepared migration file ONLY — apply manually in Supabase SQL Editor.
--       Safe & idempotent. Never sets, logs, or contains any IBAN value.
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

-- Private admin-only config table (owner enters real values later in Admin)
CREATE TABLE IF NOT EXISTS public.app_admin_config (
    key text PRIMARY KEY,
    value text NOT NULL DEFAULT '',
    updated_at timestamptz NOT NULL DEFAULT now(),
    updated_by uuid NULL REFERENCES auth.users(id) ON DELETE SET NULL
);
ALTER TABLE public.app_admin_config ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.app_admin_config FROM anon;
REVOKE ALL ON public.app_admin_config FROM PUBLIC;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.app_admin_config TO authenticated;

DROP POLICY IF EXISTS "app_admin_config_admin_only" ON public.app_admin_config;
CREATE POLICY "app_admin_config_admin_only"
    ON public.app_admin_config FOR ALL
    TO authenticated
    USING (public.is_admin())
    WITH CHECK (public.is_admin());

-- Move any existing payment keys out of public app_config into app_admin_config
INSERT INTO public.app_admin_config (key, value, updated_at)
SELECT 'payment_iban', COALESCE(value, ''), now()
  FROM public.app_config
 WHERE lower(key) IN ('payment_iban', 'iban')
LIMIT 1
ON CONFLICT (key) DO NOTHING;

INSERT INTO public.app_admin_config (key, value, updated_at)
SELECT lower(key), COALESCE(value, ''), now()
  FROM public.app_config
 WHERE lower(key) IN ('payment_beneficiary', 'payment_bic', 'payment_bank')
ON CONFLICT (key) DO NOTHING;

-- Guarantee empty blank placeholders exist in admin-only table (no IBAN stored)
INSERT INTO public.app_admin_config (key, value)
VALUES
    ('payment_beneficiary', ''),
    ('payment_iban', ''),
    ('payment_bic', ''),
    ('payment_bank', '')
ON CONFLICT (key) DO NOTHING;

-- Delete payment keys from public app_config so anon/clients can never read them
DELETE FROM public.app_config
 WHERE lower(key) IN ('payment_iban', 'iban', 'payment_beneficiary', 'payment_bic', 'payment_bank');

-- Safe public read-only view exposing ONLY landing_base_url
CREATE OR REPLACE VIEW public.public_app_config AS
SELECT key, value, updated_at
  FROM public.app_config
 WHERE key = 'landing_base_url';

GRANT SELECT ON public.public_app_config TO anon, authenticated;

-- -----------------------------------------------------------------------------
-- 1b. SECURITY DEFINER RPC: public.get_payment_details()
--     Returns beneficiary / iban / bic / bank from app_admin_config ONLY to
--     authenticated craftsman (paying EUR 3/mo) or admin. Never anon/client/guest.
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.get_payment_details()
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid uuid;
    v_allowed boolean := false;
    v_beneficiary text := '';
    v_iban text := '';
    v_bic text := '';
    v_bank text := '';
BEGIN
    v_uid := auth.uid();
    IF v_uid IS NULL THEN
        RAISE EXCEPTION 'Forbidden: authentication required' USING ERRCODE = '42501';
    END IF;

    IF public.is_admin() THEN
        v_allowed := true;
    ELSIF EXISTS (
        SELECT 1
          FROM public.profiles
         WHERE id = v_uid
           AND lower(COALESCE(role, '')) = 'craftsman'
    ) THEN
        v_allowed := true;
    END IF;

    IF NOT v_allowed THEN
        RAISE EXCEPTION 'Forbidden: payment details restricted to craftsmen and admins' USING ERRCODE = '42501';
    END IF;

    SELECT COALESCE(MAX(CASE WHEN key = 'payment_beneficiary' THEN value END), ''),
           COALESCE(MAX(CASE WHEN key = 'payment_iban' THEN value END), ''),
           COALESCE(MAX(CASE WHEN key = 'payment_bic' THEN value END), ''),
           COALESCE(MAX(CASE WHEN key = 'payment_bank' THEN value END), '')
      INTO v_beneficiary, v_iban, v_bic, v_bank
      FROM public.app_admin_config
     WHERE key IN ('payment_beneficiary', 'payment_iban', 'payment_bic', 'payment_bank');

    RETURN jsonb_build_object(
        'beneficiary', COALESCE(v_beneficiary, ''),
        'iban', COALESCE(v_iban, ''),
        'bic', COALESCE(v_bic, ''),
        'bank', COALESCE(v_bank, '')
    );
END;
$$;

REVOKE ALL ON FUNCTION public.get_payment_details() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.get_payment_details() TO authenticated;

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
    IF EXISTS (
        SELECT 1 FROM information_schema.tables
         WHERE table_schema = 'public' AND table_name = 'profiles'
    ) THEN
        DROP TRIGGER IF EXISTS trg_prevent_profile_self_promotion ON public.profiles;
        CREATE TRIGGER trg_prevent_profile_self_promotion
            BEFORE INSERT OR UPDATE ON public.profiles
            FOR EACH ROW EXECUTE FUNCTION public.prevent_profile_self_promotion();
    END IF;
END $$;

-- -----------------------------------------------------------------------------
-- 3. DEF-10: Deterministic 550m-950m location fuzzing on REAL live columns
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

-- Backfill public.professionals using REAL columns (exact_lat / exact_lng -> approx_lat / approx_lng)
DO $$
DECLARE
    v_has_exact_lat boolean;
    v_has_exact_lng boolean;
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.tables
         WHERE table_schema = 'public' AND table_name = 'professionals'
    ) THEN
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS approx_lat double precision NULL;
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS approx_lng double precision NULL;
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS approx_area_label text NULL;

        SELECT EXISTS (
            SELECT 1 FROM information_schema.columns
             WHERE table_schema = 'public' AND table_name = 'professionals' AND column_name = 'exact_lat'
        ) INTO v_has_exact_lat;

        SELECT EXISTS (
            SELECT 1 FROM information_schema.columns
             WHERE table_schema = 'public' AND table_name = 'professionals' AND column_name = 'exact_lng'
        ) INTO v_has_exact_lng;

        IF v_has_exact_lat AND v_has_exact_lng THEN
            EXECUTE $sql$
                UPDATE public.professionals
                   SET approx_lat = public.ofiya_fuzz_lat(id::text, exact_lat::double precision),
                       approx_lng = public.ofiya_fuzz_lng(id::text, exact_lat::double precision, exact_lng::double precision)
                 WHERE exact_lat IS NOT NULL
                   AND exact_lng IS NOT NULL
                   AND (
                       approx_lat IS NULL
                       OR approx_lng IS NULL
                       OR approx_lat::double precision = exact_lat::double precision
                       OR approx_lng::double precision = exact_lng::double precision
                   )
            $sql$;
        END IF;
    END IF;
END $$;

-- Also fuzz public.craftsmen (approx_lat / approx_lng vs latitude / longitude) when those columns exist
DO $$
DECLARE
    v_has_lat boolean;
    v_has_lng boolean;
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.tables
         WHERE table_schema = 'public' AND table_name = 'craftsmen' AND table_type = 'BASE TABLE'
    ) THEN
        SELECT EXISTS (
            SELECT 1 FROM information_schema.columns
             WHERE table_schema = 'public' AND table_name = 'craftsmen' AND column_name = 'latitude'
        ) INTO v_has_lat;

        SELECT EXISTS (
            SELECT 1 FROM information_schema.columns
             WHERE table_schema = 'public' AND table_name = 'craftsmen' AND column_name = 'longitude'
        ) INTO v_has_lng;

        IF v_has_lat AND v_has_lng THEN
            ALTER TABLE public.craftsmen ADD COLUMN IF NOT EXISTS approx_lat double precision NULL;
            ALTER TABLE public.craftsmen ADD COLUMN IF NOT EXISTS approx_lng double precision NULL;

            EXECUTE $sql$
                UPDATE public.craftsmen
                   SET approx_lat = public.ofiya_fuzz_lat(id::text, latitude::double precision),
                       approx_lng = public.ofiya_fuzz_lng(id::text, latitude::double precision, longitude::double precision)
                 WHERE latitude IS NOT NULL
                   AND longitude IS NOT NULL
                   AND (
                       approx_lat IS NULL
                       OR approx_lng IS NULL
                       OR approx_lat::double precision = latitude::double precision
                       OR approx_lng::double precision = longitude::double precision
                   )
            $sql$;
        END IF;
    END IF;
END $$;

-- -----------------------------------------------------------------------------
-- 4. DEF-12: Drop duplicate craftsmen_public_catalog view ONLY.
--    Keep existing safe public.public_catalog view untouched (joins craftsmen c
--    JOIN professionals p ON p.id = c.id JOIN cities, exposes approx_lat/approx_lng
--    only and never exact coordinates).
-- -----------------------------------------------------------------------------
DROP VIEW IF EXISTS public.craftsmen_public_catalog;

-- -----------------------------------------------------------------------------
-- 5. DEF-13: Scrub any legacy plaintext completion_code values
-- -----------------------------------------------------------------------------
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.tables
         WHERE table_schema = 'public' AND table_name = 'job_requests' AND table_type = 'BASE TABLE'
    ) AND EXISTS (
        SELECT 1 FROM information_schema.columns
         WHERE table_schema = 'public' AND table_name = 'job_requests' AND column_name = 'completion_code'
    ) THEN
        EXECUTE 'UPDATE public.job_requests SET completion_code = NULL WHERE completion_code IS NOT NULL';
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.tables
         WHERE table_schema = 'public' AND table_name = 'service_requests' AND table_type = 'BASE TABLE'
    ) AND EXISTS (
        SELECT 1 FROM information_schema.columns
         WHERE table_schema = 'public' AND table_name = 'service_requests' AND column_name = 'completion_code'
    ) THEN
        EXECUTE 'UPDATE public.service_requests SET completion_code = NULL WHERE completion_code IS NOT NULL';
    END IF;
END $$;
