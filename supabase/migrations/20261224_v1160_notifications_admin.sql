-- =============================================================================
-- OfiYa v1.16.0 (versionCode 18) — Notifications & Admin Expansion Migration
-- Target project: knmbcwufwrbholirzlxa
-- NOTE: Prepared migration file ONLY — NOT applied automatically to Supabase.
--       Apply manually in Supabase SQL Editor or via `supabase db push`.
--       Safe & idempotent: uses IF NOT EXISTS, ADD COLUMN IF NOT EXISTS,
--       and DROP POLICY IF EXISTS before CREATE POLICY.
-- =============================================================================

-- 1) Profiles: persisted locale, notification opt-out flag & category prefs JSON
ALTER TABLE IF EXISTS public.profiles
    ADD COLUMN IF NOT EXISTS language text NOT NULL DEFAULT 'es',
    ADD COLUMN IF NOT EXISTS notifications_opt_out boolean NOT NULL DEFAULT false,
    ADD COLUMN IF NOT EXISTS notification_prefs jsonb NOT NULL DEFAULT '{}'::jsonb;

-- 2) Device tokens: canonical fcm_token key + Huawei/device metadata + owner RLS
CREATE TABLE IF NOT EXISTS public.device_tokens (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    fcm_token text NOT NULL,
    platform text NOT NULL DEFAULT 'android',
    device_model text NULL,
    device_manufacturer text NULL,
    app_version text NULL,
    locale text NOT NULL DEFAULT 'es',
    is_active boolean NOT NULL DEFAULT true,
    last_seen_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    created_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.device_tokens
    ADD COLUMN IF NOT EXISTS fcm_token text,
    ADD COLUMN IF NOT EXISTS platform text NOT NULL DEFAULT 'android',
    ADD COLUMN IF NOT EXISTS device_model text NULL,
    ADD COLUMN IF NOT EXISTS device_manufacturer text NULL,
    ADD COLUMN IF NOT EXISTS app_version text NULL,
    ADD COLUMN IF NOT EXISTS locale text NOT NULL DEFAULT 'es',
    ADD COLUMN IF NOT EXISTS is_active boolean NOT NULL DEFAULT true,
    ADD COLUMN IF NOT EXISTS last_seen_at timestamptz NOT NULL DEFAULT now(),
    ADD COLUMN IF NOT EXISTS updated_at timestamptz NOT NULL DEFAULT now();

CREATE UNIQUE INDEX IF NOT EXISTS device_tokens_fcm_token_key
    ON public.device_tokens(fcm_token);

CREATE INDEX IF NOT EXISTS idx_device_tokens_user_active
    ON public.device_tokens(user_id, is_active);

ALTER TABLE public.device_tokens ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "device_tokens_owner_select" ON public.device_tokens;
CREATE POLICY "device_tokens_owner_select"
    ON public.device_tokens FOR SELECT
    TO authenticated
    USING (auth.uid() = user_id OR public.is_admin());

DROP POLICY IF EXISTS "device_tokens_owner_insert" ON public.device_tokens;
CREATE POLICY "device_tokens_owner_insert"
    ON public.device_tokens FOR INSERT
    TO authenticated
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "device_tokens_owner_update" ON public.device_tokens;
CREATE POLICY "device_tokens_owner_update"
    ON public.device_tokens FOR UPDATE
    TO authenticated
    USING (auth.uid() = user_id)
    WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "device_tokens_owner_delete" ON public.device_tokens;
CREATE POLICY "device_tokens_owner_delete"
    ON public.device_tokens FOR DELETE
    TO authenticated
    USING (auth.uid() = user_id);

-- 3) Notifications: category, locale, structured payload JSON + unread poll index
ALTER TABLE IF EXISTS public.notifications
    ADD COLUMN IF NOT EXISTS category text NULL,
    ADD COLUMN IF NOT EXISTS locale text NOT NULL DEFAULT 'es',
    ADD COLUMN IF NOT EXISTS data_json jsonb NOT NULL DEFAULT '{}'::jsonb;

CREATE INDEX IF NOT EXISTS idx_notifications_user_read_created
    ON public.notifications(user_id, read, created_at DESC);

-- 4) Push campaigns: multilingual ES/CA/EN/FR content, city/trade filters, schedule, deep link
CREATE TABLE IF NOT EXISTS public.push_campaigns (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    title text NOT NULL,
    body text NOT NULL,
    audience text NOT NULL DEFAULT 'all',
    status text NOT NULL DEFAULT 'draft',
    created_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.push_campaigns
    ADD COLUMN IF NOT EXISTS title_es text NULL,
    ADD COLUMN IF NOT EXISTS title_ca text NULL,
    ADD COLUMN IF NOT EXISTS title_en text NULL,
    ADD COLUMN IF NOT EXISTS title_fr text NULL,
    ADD COLUMN IF NOT EXISTS body_es text NULL,
    ADD COLUMN IF NOT EXISTS body_ca text NULL,
    ADD COLUMN IF NOT EXISTS body_en text NULL,
    ADD COLUMN IF NOT EXISTS body_fr text NULL,
    ADD COLUMN IF NOT EXISTS target_city text NULL,
    ADD COLUMN IF NOT EXISTS target_trade text NULL,
    ADD COLUMN IF NOT EXISTS scheduled_at timestamptz NULL,
    ADD COLUMN IF NOT EXISTS deep_link text NULL,
    ADD COLUMN IF NOT EXISTS notification_type text NOT NULL DEFAULT 'marketing';

ALTER TABLE public.push_campaigns ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "push_campaigns_admin_all" ON public.push_campaigns;
CREATE POLICY "push_campaigns_admin_all"
    ON public.push_campaigns FOR ALL
    TO authenticated
    USING (public.is_admin())
    WITH CHECK (public.is_admin());

-- 5) Admin audit logs: trace subscription, verification, and campaign actions
CREATE TABLE IF NOT EXISTS public.admin_audit_logs (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id uuid NULL REFERENCES auth.users(id) ON DELETE SET NULL,
    action text NOT NULL,
    target_table text NOT NULL,
    details text NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.admin_audit_logs ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "admin_audit_logs_admin_select" ON public.admin_audit_logs;
CREATE POLICY "admin_audit_logs_admin_select"
    ON public.admin_audit_logs FOR SELECT
    TO authenticated
    USING (public.is_admin());

DROP POLICY IF EXISTS "admin_audit_logs_admin_insert" ON public.admin_audit_logs;
CREATE POLICY "admin_audit_logs_admin_insert"
    ON public.admin_audit_logs FOR INSERT
    TO authenticated
    WITH CHECK (public.is_admin());
