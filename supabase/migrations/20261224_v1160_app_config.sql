-- =============================================================================
-- OfiYa v1.16.0 (versionCode 18) — App Config Migration (Prepared ONLY)
-- Target project: knmbcwufwrbholirzlxa
-- NOTE: Prepared migration file ONLY — NOT applied automatically to Supabase.
--       Apply manually in Supabase SQL Editor or via `supabase db push`.
--       Safe & idempotent: uses IF NOT EXISTS, DROP POLICY IF EXISTS, ON CONFLICT.
-- =============================================================================

CREATE TABLE IF NOT EXISTS public.app_config (
    key text PRIMARY KEY,
    value text NOT NULL,
    description text NULL,
    updated_at timestamptz NOT NULL DEFAULT now(),
    updated_by uuid NULL REFERENCES auth.users(id) ON DELETE SET NULL
);

ALTER TABLE public.app_config ENABLE ROW LEVEL SECURITY;

-- Public/authenticated read allowed ONLY for safe landing configuration key (or admin)
DROP POLICY IF EXISTS "app_config_select_landing_or_admin" ON public.app_config;
CREATE POLICY "app_config_select_landing_or_admin"
    ON public.app_config FOR SELECT
    TO anon, authenticated
    USING (
        key = 'landing_base_url'
        OR public.is_admin()
    );

-- Only admins can insert, update, or delete app_config rows
DROP POLICY IF EXISTS "app_config_admin_insert" ON public.app_config;
CREATE POLICY "app_config_admin_insert"
    ON public.app_config FOR INSERT
    TO authenticated
    WITH CHECK (public.is_admin());

DROP POLICY IF EXISTS "app_config_admin_update" ON public.app_config;
CREATE POLICY "app_config_admin_update"
    ON public.app_config FOR UPDATE
    TO authenticated
    USING (public.is_admin())
    WITH CHECK (public.is_admin());

DROP POLICY IF EXISTS "app_config_admin_delete" ON public.app_config;
CREATE POLICY "app_config_admin_delete"
    ON public.app_config FOR DELETE
    TO authenticated
    USING (public.is_admin());

-- Keep existing landing_base_url untouched if already configured; seed safe placeholder otherwise
INSERT INTO public.app_config (key, value, description)
VALUES (
    'landing_base_url',
    'https://CONFIGURE_LANDING_URL.invalid',
    'Editable base URL for OfiYa download landing pages shared in Admin panel'
)
ON CONFLICT (key) DO NOTHING;
