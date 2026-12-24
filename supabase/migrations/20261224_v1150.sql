-- =============================================================================
-- OfiYa v1.15.0 (versionCode 17) — Defensive, Idempotent Production Migration
-- Target project: knmbcwufwrbholirzlxa
-- NOTE: Apply manually in Supabase SQL Editor or via `supabase db push`.
--       This file is NOT automatically applied from the app repository.
--       Safe to re-run: uses IF NOT EXISTS, DROP POLICY IF EXISTS, and DO guards.
--       NEVER deletes auth.users rows.
-- =============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- -----------------------------------------------------------------------------
-- 1. Core helper: is_admin()
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.is_admin()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.profiles p
        WHERE p.id = auth.uid()
          AND lower(COALESCE(p.role, '')) = 'admin'
    );
$$;

REVOKE ALL ON FUNCTION public.is_admin() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.is_admin() TO anon, authenticated;

-- -----------------------------------------------------------------------------
-- 2. Seed exclusion flag & safe column additions (idempotent)
-- -----------------------------------------------------------------------------
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'profiles') THEN
        ALTER TABLE public.profiles ADD COLUMN IF NOT EXISTS is_seed boolean NOT NULL DEFAULT false;
        ALTER TABLE public.profiles ADD COLUMN IF NOT EXISTS phone_consent_whatsapp boolean NOT NULL DEFAULT false;
        ALTER TABLE public.profiles ADD COLUMN IF NOT EXISTS last_seen_at timestamptz NULL;
        -- Mark @ofiya.internal seed accounts without deleting auth.users
        UPDATE public.profiles
           SET is_seed = true
         WHERE lower(COALESCE(email, '')) LIKE '%@ofiya.internal';
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'professionals') THEN
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS approved_for_listing boolean NOT NULL DEFAULT false;
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS is_seed boolean NOT NULL DEFAULT false;
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS service_radius_km double precision NOT NULL DEFAULT 25.0;
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS approx_lat double precision NULL;
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS approx_lng double precision NULL;
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS approx_area_label text NULL;
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS response_time_minutes integer NULL;
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS jobs_completed_count integer NOT NULL DEFAULT 0;
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS before_photo_url text NULL;
        ALTER TABLE public.professionals ADD COLUMN IF NOT EXISTS after_photo_url text NULL;
        UPDATE public.professionals pr
           SET is_seed = true
          FROM public.profiles p
         WHERE pr.id = p.id
           AND p.is_seed = true;
    END IF;

    -- Backing writable table for service_requests view (job_requests preferred; fallback service_requests if base table)
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'job_requests' AND table_type = 'BASE TABLE') THEN
        ALTER TABLE public.job_requests ADD COLUMN IF NOT EXISTS completion_code_hash text NULL;
        ALTER TABLE public.job_requests ADD COLUMN IF NOT EXISTS completion_code_salt text NULL;
        ALTER TABLE public.job_requests ADD COLUMN IF NOT EXISTS completion_code_expires_at timestamptz NULL;
        ALTER TABLE public.job_requests ADD COLUMN IF NOT EXISTS completion_code_attempts integer NOT NULL DEFAULT 0;
        ALTER TABLE public.job_requests ADD COLUMN IF NOT EXISTS price_offer_eur numeric(10,2) NULL;
        ALTER TABLE public.job_requests ADD COLUMN IF NOT EXISTS price_offer_status text NOT NULL DEFAULT 'none';
        ALTER TABLE public.job_requests ADD COLUMN IF NOT EXISTS cancellation_reason text NULL;
        ALTER TABLE public.job_requests ADD COLUMN IF NOT EXISTS cancelled_at timestamptz NULL;
        ALTER TABLE public.job_requests ADD COLUMN IF NOT EXISTS accepted_at timestamptz NULL;
        ALTER TABLE public.job_requests ADD COLUMN IF NOT EXISTS completed_at timestamptz NULL;
        ALTER TABLE public.job_requests ADD COLUMN IF NOT EXISTS photo_urls text[] NOT NULL DEFAULT ARRAY[]::text[];
        ALTER TABLE public.job_requests ADD COLUMN IF NOT EXISTS checklist_json jsonb NULL;
    ELSIF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'service_requests' AND table_type = 'BASE TABLE') THEN
        ALTER TABLE public.service_requests ADD COLUMN IF NOT EXISTS completion_code_hash text NULL;
        ALTER TABLE public.service_requests ADD COLUMN IF NOT EXISTS completion_code_salt text NULL;
        ALTER TABLE public.service_requests ADD COLUMN IF NOT EXISTS completion_code_expires_at timestamptz NULL;
        ALTER TABLE public.service_requests ADD COLUMN IF NOT EXISTS completion_code_attempts integer NOT NULL DEFAULT 0;
        ALTER TABLE public.service_requests ADD COLUMN IF NOT EXISTS price_offer_eur numeric(10,2) NULL;
        ALTER TABLE public.service_requests ADD COLUMN IF NOT EXISTS price_offer_status text NOT NULL DEFAULT 'none';
        ALTER TABLE public.service_requests ADD COLUMN IF NOT EXISTS cancellation_reason text NULL;
        ALTER TABLE public.service_requests ADD COLUMN IF NOT EXISTS cancelled_at timestamptz NULL;
        ALTER TABLE public.service_requests ADD COLUMN IF NOT EXISTS accepted_at timestamptz NULL;
        ALTER TABLE public.service_requests ADD COLUMN IF NOT EXISTS completed_at timestamptz NULL;
        ALTER TABLE public.service_requests ADD COLUMN IF NOT EXISTS photo_urls text[] NOT NULL DEFAULT ARRAY[]::text[];
        ALTER TABLE public.service_requests ADD COLUMN IF NOT EXISTS checklist_json jsonb NULL;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'subscriptions') THEN
        ALTER TABLE public.subscriptions ADD COLUMN IF NOT EXISTS period_start timestamptz NULL;
        ALTER TABLE public.subscriptions ADD COLUMN IF NOT EXISTS period_end timestamptz NULL;
        ALTER TABLE public.subscriptions ADD COLUMN IF NOT EXISTS is_first_100 boolean NOT NULL DEFAULT false;
        ALTER TABLE public.subscriptions ADD COLUMN IF NOT EXISTS first_100_code text NULL;
        ALTER TABLE public.subscriptions ADD COLUMN IF NOT EXISTS payment_reference text NULL;
        ALTER TABLE public.subscriptions ADD COLUMN IF NOT EXISTS credit_days integer NOT NULL DEFAULT 0;
        ALTER TABLE public.subscriptions ADD COLUMN IF NOT EXISTS admin_reviewed_by uuid NULL;
        ALTER TABLE public.subscriptions ADD COLUMN IF NOT EXISTS admin_reviewed_at timestamptz NULL;
        ALTER TABLE public.subscriptions ADD COLUMN IF NOT EXISTS amount_eur numeric(10,2) NOT NULL DEFAULT 3.00;
        ALTER TABLE public.subscriptions ADD COLUMN IF NOT EXISTS currency text NOT NULL DEFAULT 'EUR';
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'app_versions') THEN
        ALTER TABLE public.app_versions ADD COLUMN IF NOT EXISTS apk_sha256 text NULL;
        ALTER TABLE public.app_versions ADD COLUMN IF NOT EXISTS apk_size bigint NULL;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'messages') THEN
        ALTER TABLE public.messages ADD COLUMN IF NOT EXISTS attachment_bucket text NULL;
        ALTER TABLE public.messages ADD COLUMN IF NOT EXISTS attachment_path text NULL;
        ALTER TABLE public.messages ADD COLUMN IF NOT EXISTS attachment_name text NULL;
    END IF;
END
$$;

-- Unique payment reference index (ignore nulls/blanks)
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = 'public' AND table_name = 'subscriptions' AND column_name = 'payment_reference') THEN
        CREATE UNIQUE INDEX IF NOT EXISTS idx_subscriptions_payment_reference_unique
            ON public.subscriptions (payment_reference)
            WHERE payment_reference IS NOT NULL AND btrim(payment_reference) <> '';
    END IF;
END
$$;

-- -----------------------------------------------------------------------------
-- 3. No self-promotion triggers (role, is_seed, verified, rating, approval)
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
        IF lower(COALESCE(NEW.role, 'client')) = 'admin' THEN
            NEW.role := 'client';
        END IF;
        NEW.is_seed := false;
    ELSIF TG_OP = 'UPDATE' THEN
        NEW.role := OLD.role;
        NEW.is_seed := OLD.is_seed;
    END IF;
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION public.prevent_professional_self_promotion()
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
        NEW.is_verified := false;
        NEW.approved_for_listing := false;
        NEW.is_seed := false;
        NEW.jobs_completed_count := 0;
    ELSIF TG_OP = 'UPDATE' THEN
        NEW.is_verified := OLD.is_verified;
        NEW.approved_for_listing := OLD.approved_for_listing;
        NEW.is_seed := OLD.is_seed;
        NEW.jobs_completed_count := OLD.jobs_completed_count;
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

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'professionals') THEN
        DROP TRIGGER IF EXISTS trg_prevent_professional_self_promotion ON public.professionals;
        CREATE TRIGGER trg_prevent_professional_self_promotion
            BEFORE INSERT OR UPDATE ON public.professionals
            FOR EACH ROW EXECUTE FUNCTION public.prevent_professional_self_promotion();
    END IF;
END
$$;

-- -----------------------------------------------------------------------------
-- 4. Public safe catalog view (excludes iban, phone, exact location, is_seed)
--    Write path note: App writes directly to public.professionals and
--    public.job_requests; view remains read-only safe catalog projection.
-- -----------------------------------------------------------------------------
CREATE OR REPLACE VIEW public.craftsmen_public_catalog AS
SELECT
    pr.id,
    p.full_name,
    p.avatar_url,
    p.city,
    pr.bio_es,
    pr.hourly_rate_eur,
    pr.portfolio_urls,
    pr.is_verified,
    pr.approved_for_listing,
    pr.approx_lat,
    pr.approx_lng,
    pr.approx_area_label,
    pr.service_radius_km,
    pr.response_time_minutes,
    pr.jobs_completed_count,
    pr.before_photo_url,
    pr.after_photo_url
FROM public.professionals pr
JOIN public.profiles p ON p.id = pr.id
WHERE COALESCE(p.is_seed, false) = false
  AND COALESCE(pr.is_seed, false) = false
  AND COALESCE(p.is_active, true) = true
  AND (COALESCE(pr.approved_for_listing, false) = true OR COALESCE(pr.is_verified, false) = true);

GRANT SELECT ON public.craftsmen_public_catalog TO anon, authenticated;

-- Admin duplicate-account detection view (never exposed publicly)
CREATE OR REPLACE VIEW public.admin_duplicate_accounts AS
SELECT
    lower(COALESCE(pr.business_phone, '')) AS match_value,
    'business_phone'::text AS match_type,
    count(*) AS account_count,
    array_agg(pr.id) AS profile_ids
FROM public.professionals pr
WHERE btrim(COALESCE(pr.business_phone, '')) <> ''
  AND COALESCE(pr.is_seed, false) = false
GROUP BY lower(COALESCE(pr.business_phone, ''))
HAVING count(*) > 1;

REVOKE ALL ON public.admin_duplicate_accounts FROM PUBLIC;
GRANT SELECT ON public.admin_duplicate_accounts TO authenticated;

-- -----------------------------------------------------------------------------
-- 5. Hashed completion code RPCs (pgcrypto, expiry, max 5 attempts, never plaintext)
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.set_completion_code(
    p_request_id text,
    p_plain_code text,
    p_ttl_hours integer DEFAULT 168
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_salt text;
    v_hash text;
    v_uid uuid := auth.uid();
    v_updated integer := 0;
BEGIN
    IF v_uid IS NULL OR p_request_id IS NULL OR length(btrim(COALESCE(p_plain_code, ''))) < 4 THEN
        RETURN false;
    END IF;
    v_salt := encode(gen_random_bytes(16), 'hex');
    v_hash := encode(digest(v_salt || ':' || btrim(p_plain_code), 'sha256'), 'hex');

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'job_requests' AND table_type = 'BASE TABLE') THEN
        UPDATE public.job_requests
           SET completion_code_salt = v_salt,
               completion_code_hash = v_hash,
               completion_code_expires_at = NOW() + make_interval(hours => GREATEST(1, LEAST(p_ttl_hours, 720))),
               completion_code_attempts = 0
         WHERE id::text = p_request_id
           AND (client_id = v_uid OR public.is_admin());
        GET DIAGNOSTICS v_updated = ROW_COUNT;
    END IF;
    RETURN v_updated > 0;
END;
$$;

CREATE OR REPLACE FUNCTION public.verify_completion_code(
    p_request_id text,
    p_code text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_salt text;
    v_hash text;
    v_expires timestamptz;
    v_attempts integer;
    v_craftsman uuid;
    v_computed text;
BEGIN
    IF v_uid IS NULL THEN
        RETURN jsonb_build_object('ok', false, 'reason', 'unauthorized');
    END IF;
    IF length(btrim(COALESCE(p_code, ''))) = 0 THEN
        RETURN jsonb_build_object('ok', false, 'reason', 'empty_code');
    END IF;

    SELECT craftsman_id, completion_code_salt, completion_code_hash, completion_code_expires_at, COALESCE(completion_code_attempts, 0)
      INTO v_craftsman, v_salt, v_hash, v_expires, v_attempts
      FROM public.job_requests
     WHERE id::text = p_request_id;

    IF NOT FOUND THEN
        RETURN jsonb_build_object('ok', false, 'reason', 'not_found');
    END IF;
    IF v_craftsman <> v_uid AND NOT public.is_admin() THEN
        RETURN jsonb_build_object('ok', false, 'reason', 'forbidden');
    END IF;
    IF v_hash IS NULL OR v_salt IS NULL THEN
        RETURN jsonb_build_object('ok', false, 'reason', 'not_set');
    END IF;
    IF v_expires IS NOT NULL AND NOW() > v_expires THEN
        RETURN jsonb_build_object('ok', false, 'reason', 'expired');
    END IF;
    IF v_attempts >= 5 THEN
        RETURN jsonb_build_object('ok', false, 'reason', 'too_many_attempts');
    END IF;

    v_computed := encode(digest(v_salt || ':' || btrim(p_code), 'sha256'), 'hex');
    IF v_computed <> v_hash THEN
        UPDATE public.job_requests
           SET completion_code_attempts = COALESCE(completion_code_attempts, 0) + 1
         WHERE id::text = p_request_id;
        RETURN jsonb_build_object('ok', false, 'reason', 'mismatch', 'attempts_left', GREATEST(0, 4 - v_attempts));
    END IF;

    UPDATE public.job_requests
       SET status = 'completed',
           completed_at = NOW(),
           completion_code_hash = NULL,
           completion_code_salt = NULL
     WHERE id::text = p_request_id;

    UPDATE public.professionals
       SET jobs_completed_count = COALESCE(jobs_completed_count, 0) + 1
     WHERE id = v_craftsman;

    RETURN jsonb_build_object('ok', true, 'status', 'completed');
END;
$$;

REVOKE ALL ON FUNCTION public.set_completion_code(text, text, integer) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.set_completion_code(text, text, integer) TO authenticated;
REVOKE ALL ON FUNCTION public.verify_completion_code(text, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.verify_completion_code(text, text) TO authenticated;

-- -----------------------------------------------------------------------------
-- 6. New tables: support_ticket_messages, support_ticket_attachments, rate_limit_events
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.support_ticket_messages (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id text NOT NULL,
    sender_id uuid NULL,
    sender_role text NOT NULL DEFAULT 'user' CHECK (sender_role IN ('user', 'admin', 'system')),
    body text NOT NULL CHECK (char_length(body) BETWEEN 1 AND 4000),
    created_at timestamptz NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.support_ticket_attachments (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id text NOT NULL,
    uploader_id uuid NULL,
    bucket text NOT NULL DEFAULT 'job-photos',
    object_path text NOT NULL,
    mime_type text NULL,
    size_bytes bigint NULL,
    created_at timestamptz NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.rate_limit_events (
    id bigserial PRIMARY KEY,
    user_id uuid NULL,
    action_key text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT NOW()
);

CREATE OR REPLACE FUNCTION public.check_rate_limit(
    p_action text,
    p_max_count integer DEFAULT 20,
    p_window_seconds integer DEFAULT 60
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_uid uuid := auth.uid();
    v_cnt integer;
BEGIN
    IF v_uid IS NULL THEN
        RETURN false;
    END IF;
    SELECT count(*)
      INTO v_cnt
      FROM public.rate_limit_events
     WHERE user_id = v_uid
       AND action_key = p_action
       AND created_at >= NOW() - make_interval(secs => GREATEST(1, p_window_seconds));
    IF v_cnt >= GREATEST(1, p_max_count) THEN
        RETURN false;
    END IF;
    INSERT INTO public.rate_limit_events (user_id, action_key) VALUES (v_uid, p_action);
    RETURN true;
END;
$$;

REVOKE ALL ON FUNCTION public.check_rate_limit(text, integer, integer) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.check_rate_limit(text, integer, integer) TO authenticated;

-- -----------------------------------------------------------------------------
-- 7. app_versions hardening (admin-write only, HTTPS apk_url, monotonic version_code)
-- -----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.enforce_monotonic_app_version()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    v_max_code integer;
BEGIN
    IF TG_OP = 'INSERT' THEN
        SELECT COALESCE(max(version_code), 0) INTO v_max_code FROM public.app_versions;
        IF NEW.version_code <= v_max_code THEN
            RAISE EXCEPTION 'version_code (%) must be greater than current max (%)', NEW.version_code, v_max_code;
        END IF;
    END IF;
    IF NEW.apk_url IS NOT NULL AND lower(btrim(NEW.apk_url)) NOT LIKE 'https://%' THEN
        RAISE EXCEPTION 'apk_url must use https://';
    END IF;
    RETURN NEW;
END;
$$;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'app_versions') THEN
        ALTER TABLE public.app_versions ENABLE ROW LEVEL SECURITY;

        DROP POLICY IF EXISTS "app_versions_public_read" ON public.app_versions;
        CREATE POLICY "app_versions_public_read"
            ON public.app_versions FOR SELECT TO anon, authenticated USING (true);

        DROP POLICY IF EXISTS "app_versions_admin_write" ON public.app_versions;
        CREATE POLICY "app_versions_admin_write"
            ON public.app_versions FOR ALL TO authenticated
            USING (public.is_admin())
            WITH CHECK (public.is_admin());

        DROP TRIGGER IF EXISTS trg_monotonic_app_version ON public.app_versions;
        CREATE TRIGGER trg_monotonic_app_version
            BEFORE INSERT OR UPDATE ON public.app_versions
            FOR EACH ROW EXECUTE FUNCTION public.enforce_monotonic_app_version();
    END IF;
END
$$;

-- -----------------------------------------------------------------------------
-- 8. Core RLS matrix hardening (notifications not forgeable, support/rate-limit)
-- -----------------------------------------------------------------------------
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'notifications') THEN
        ALTER TABLE public.notifications ENABLE ROW LEVEL SECURITY;
        DROP POLICY IF EXISTS "notifications_insert_own_or_admin" ON public.notifications;
        CREATE POLICY "notifications_insert_own_or_admin"
            ON public.notifications FOR INSERT TO authenticated
            WITH CHECK (user_id = auth.uid() OR public.is_admin());
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'support_ticket_messages') THEN
        ALTER TABLE public.support_ticket_messages ENABLE ROW LEVEL SECURITY;
        DROP POLICY IF EXISTS "ticket_msgs_read_own_or_admin" ON public.support_ticket_messages;
        CREATE POLICY "ticket_msgs_read_own_or_admin"
            ON public.support_ticket_messages FOR SELECT TO authenticated
            USING (sender_id = auth.uid() OR public.is_admin() OR EXISTS (
                SELECT 1 FROM public.support_tickets st
                 WHERE st.id::text = support_ticket_messages.ticket_id
                   AND st.user_id = auth.uid()
            ));
        DROP POLICY IF EXISTS "ticket_msgs_insert_own_or_admin" ON public.support_ticket_messages;
        CREATE POLICY "ticket_msgs_insert_own_or_admin"
            ON public.support_ticket_messages FOR INSERT TO authenticated
            WITH CHECK ((sender_id = auth.uid() AND sender_role = 'user') OR public.is_admin());
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'rate_limit_events') THEN
        ALTER TABLE public.rate_limit_events ENABLE ROW LEVEL SECURITY;
        DROP POLICY IF EXISTS "rate_limit_admin_read" ON public.rate_limit_events;
        CREATE POLICY "rate_limit_admin_read"
            ON public.rate_limit_events FOR SELECT TO authenticated
            USING (public.is_admin());
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'support_ticket_attachments') THEN
        ALTER TABLE public.support_ticket_attachments ENABLE ROW LEVEL SECURITY;
        DROP POLICY IF EXISTS "ticket_att_read_own_or_admin" ON public.support_ticket_attachments;
        CREATE POLICY "ticket_att_read_own_or_admin"
            ON public.support_ticket_attachments FOR SELECT TO authenticated
            USING (uploader_id = auth.uid() OR public.is_admin());
        DROP POLICY IF EXISTS "ticket_att_insert_own" ON public.support_ticket_attachments;
        CREATE POLICY "ticket_att_insert_own"
            ON public.support_ticket_attachments FOR INSERT TO authenticated
            WITH CHECK (uploader_id = auth.uid() OR public.is_admin());
    END IF;
END
$$;

-- -----------------------------------------------------------------------------
-- 9. Private Storage Buckets: chat-photos & booking-photos (participant-only)
-- -----------------------------------------------------------------------------
INSERT INTO storage.buckets (id, name, public)
VALUES ('chat-photos', 'chat-photos', false)
ON CONFLICT (id) DO NOTHING;

INSERT INTO storage.buckets (id, name, public)
VALUES ('booking-photos', 'booking-photos', false)
ON CONFLICT (id) DO NOTHING;

DROP POLICY IF EXISTS "chat_photos_participant_select" ON storage.objects;
CREATE POLICY "chat_photos_participant_select"
    ON storage.objects FOR SELECT TO authenticated
    USING (
        bucket_id = 'chat-photos'
        AND (
            public.is_admin()
            OR (storage.foldername(name))[1] = auth.uid()::text
            OR EXISTS (
                SELECT 1 FROM public.job_requests jr
                 WHERE jr.id::text = (storage.foldername(name))[1]
                   AND (jr.client_id = auth.uid() OR jr.craftsman_id = auth.uid())
            )
        )
    );

DROP POLICY IF EXISTS "chat_photos_auth_insert" ON storage.objects;
CREATE POLICY "chat_photos_auth_insert"
    ON storage.objects FOR INSERT TO authenticated
    WITH CHECK (bucket_id = 'chat-photos');

DROP POLICY IF EXISTS "booking_photos_participant_select" ON storage.objects;
CREATE POLICY "booking_photos_participant_select"
    ON storage.objects FOR SELECT TO authenticated
    USING (
        bucket_id = 'booking-photos'
        AND (
            public.is_admin()
            OR (storage.foldername(name))[1] = auth.uid()::text
            OR EXISTS (
                SELECT 1 FROM public.job_requests jr
                 WHERE jr.id::text = (storage.foldername(name))[1]
                   AND (jr.client_id = auth.uid() OR jr.craftsman_id = auth.uid())
            )
        )
    );

DROP POLICY IF EXISTS "booking_photos_auth_insert" ON storage.objects;
CREATE POLICY "booking_photos_auth_insert"
    ON storage.objects FOR INSERT TO authenticated
    WITH CHECK (bucket_id = 'booking-photos');

-- -----------------------------------------------------------------------------
-- 10. Performance indexes on FKs / status / created_at
-- -----------------------------------------------------------------------------
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'job_requests' AND table_type = 'BASE TABLE') THEN
        CREATE INDEX IF NOT EXISTS idx_job_requests_status_created ON public.job_requests (status, created_at DESC);
        CREATE INDEX IF NOT EXISTS idx_job_requests_client_id ON public.job_requests (client_id);
        CREATE INDEX IF NOT EXISTS idx_job_requests_craftsman_id ON public.job_requests (craftsman_id);
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'subscriptions') THEN
        CREATE INDEX IF NOT EXISTS idx_subscriptions_status ON public.subscriptions (status);
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'support_tickets') THEN
        CREATE INDEX IF NOT EXISTS idx_support_tickets_status_created ON public.support_tickets (status, created_at DESC);
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'support_ticket_messages') THEN
        CREATE INDEX IF NOT EXISTS idx_ticket_msgs_ticket_created ON public.support_ticket_messages (ticket_id, created_at ASC);
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'rate_limit_events') THEN
        CREATE INDEX IF NOT EXISTS idx_rate_limit_user_action_ts ON public.rate_limit_events (user_id, action_key, created_at DESC);
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'app_error_reports') THEN
        CREATE INDEX IF NOT EXISTS idx_error_reports_fingerprint_status ON public.app_error_reports (fingerprint, status);
    END IF;
END
$$;

-- -----------------------------------------------------------------------------
-- 11. Optional pg_net webhook helper notes for FCM Edge Function `send-fcm-push`
--     Uncomment & set your service role secret inside Supabase Vault after
--     deploying `supabase/functions/send-fcm-push` and setting FCM_SERVICE_ACCOUNT_JSON.
-- -----------------------------------------------------------------------------
-- DO $$
-- BEGIN
--     IF EXISTS (SELECT 1 FROM pg_extension WHERE extname = 'pg_net') THEN
--         -- Example: trigger net.http_post to
--         -- https://knmbcwufwrbholirzlxa.supabase.co/functions/v1/send-fcm-push
--         -- with Authorization: Bearer <VAULT_SECRET>
--         NULL;
--     END IF;
-- END $$;
