-- OfiYa Spain v2.0 Migration: Messenger (read state, indexes, RLS, Realtime) + Auto-Update (app_versions)
-- Apply in Supabase Dashboard -> SQL Editor for project knmbcwufwrbholirzlxa.

-- 1. Messages table + read receipts
CREATE TABLE IF NOT EXISTS public.messages (
    id TEXT PRIMARY KEY,
    request_id TEXT NOT NULL,
    sender_id UUID NOT NULL,
    receiver_id UUID NOT NULL,
    sender_name TEXT NOT NULL DEFAULT '',
    text TEXT NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    read_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public.messages
    ADD COLUMN IF NOT EXISTS is_read BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE public.messages
    ADD COLUMN IF NOT EXISTS read_at TIMESTAMPTZ NULL;

CREATE INDEX IF NOT EXISTS idx_messages_request_created
    ON public.messages (request_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_messages_receiver_unread
    ON public.messages (receiver_id, is_read);

ALTER TABLE public.messages ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "messages_participant_select" ON public.messages;
CREATE POLICY "messages_participant_select"
    ON public.messages
    FOR SELECT
    TO authenticated
    USING (
        auth.uid() = sender_id
        OR auth.uid() = receiver_id
        OR EXISTS (
            SELECT 1
            FROM public.service_requests sr
            WHERE sr.id = messages.request_id
              AND (sr.client_id = auth.uid() OR sr.craftsman_id = auth.uid())
        )
    );

DROP POLICY IF EXISTS "messages_sender_insert" ON public.messages;
CREATE POLICY "messages_sender_insert"
    ON public.messages
    FOR INSERT
    TO authenticated
    WITH CHECK (auth.uid() = sender_id);

DROP POLICY IF EXISTS "messages_receiver_mark_read_update" ON public.messages;
CREATE POLICY "messages_receiver_mark_read_update"
    ON public.messages
    FOR UPDATE
    TO authenticated
    USING (auth.uid() = receiver_id)
    WITH CHECK (auth.uid() = receiver_id);

-- Enable Supabase Realtime change events for public.messages
ALTER TABLE public.messages REPLICA IDENTITY FULL;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_publication WHERE pubname = 'supabase_realtime') THEN
        IF NOT EXISTS (
            SELECT 1
            FROM pg_publication_tables
            WHERE pubname = 'supabase_realtime'
              AND schemaname = 'public'
              AND tablename = 'messages'
        ) THEN
            ALTER PUBLICATION supabase_realtime ADD TABLE public.messages;
        END IF;
    END IF;
END
$$;

-- 2. In-app updates metadata table (supplements Firebase Remote Config)
CREATE TABLE IF NOT EXISTS public.app_versions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    platform TEXT NOT NULL DEFAULT 'android',
    version_code INTEGER NOT NULL,
    version_name TEXT NOT NULL,
    download_url TEXT NOT NULL,
    release_notes_es TEXT NOT NULL DEFAULT '',
    release_notes_ca TEXT NOT NULL DEFAULT '',
    release_notes_en TEXT NOT NULL DEFAULT '',
    is_mandatory BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE public.app_versions ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "app_versions_public_read" ON public.app_versions;
CREATE POLICY "app_versions_public_read"
    ON public.app_versions
    FOR SELECT
    TO anon, authenticated
    USING (TRUE);
