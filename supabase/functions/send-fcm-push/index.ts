// OfiYa v1.16.0 — Canonical Supabase Edge Function: send-fcm-push (FCM HTTP v1)
//
// Reads FCM_SERVICE_ACCOUNT_JSON secret ONLY for Firebase Cloud Messaging OAuth2 (never legacy FCM Server Key).
// NEVER commit service account JSON or private keys to this repository.
//
// Setup & Deploy:
//   supabase secrets set FCM_SERVICE_ACCOUNT_JSON='<contents of service-account.json>'
//   supabase functions deploy send-fcm-push
//
// Supported types (21+):
//   message, booking_request, booking_offer, booking_accepted, booking_cancelled,
//   booking_completed, review, trial_reminder, payment_pending, payment_approved,
//   support_reply, dispute, error_admin_alert, new_craftsman_nearby, saved_search_match,
//   price_drop_offer, launch_countdown, re_engagement, first_100_seats_remaining,
//   update_available, marketing (+ legacy aliases: request, booking, subscription, support, ticket, error, admin_alert)

import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2.45.4";

const SUPPORTED_TYPES = new Set([
  "message",
  "booking_request",
  "booking_offer",
  "booking_accepted",
  "booking_cancelled",
  "booking_completed",
  "review",
  "trial_reminder",
  "payment_pending",
  "payment_approved",
  "support_reply",
  "dispute",
  "error_admin_alert",
  "new_craftsman_nearby",
  "saved_search_match",
  "price_drop_offer",
  "launch_countdown",
  "re_engagement",
  "first_100_seats_remaining",
  "update_available",
  "marketing",
  "request",
  "booking",
  "subscription",
  "support",
  "ticket",
  "error",
  "admin_alert",
  "system",
]);

interface PushRequestPayload {
  token?: string;
  tokens?: string[];
  userId?: string;
  user_id?: string;
  userIds?: string[];
  audience?: "all" | "client" | "clients" | "craftsman" | "craftsmen" | "admin";
  city?: string;
  trade?: string;
  type: string;
  targetId?: string;
  target_id?: string;
  requestId?: string;
  request_id?: string;
  craftsmanId?: string;
  craftsman_id?: string;
  title?: string;
  body?: string;
  title_es?: string;
  title_ca?: string;
  title_en?: string;
  title_fr?: string;
  body_es?: string;
  body_ca?: string;
  body_en?: string;
  body_fr?: string;
  language?: string;
  locale?: string;
  isTest?: boolean;
  is_test?: boolean;
  hideOnLockScreen?: boolean;
  deepLink?: string;
  deep_link?: string;
}

interface ServiceAccount {
  client_email: string;
  private_key: string;
  project_id: string;
}

interface RecipientTarget {
  token: string;
  userId?: string;
  locale: string;
  role?: string;
  optOut?: boolean;
}

const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Content-Type": "application/json",
};

function normalizeLang(raw?: string | null): "es" | "ca" | "en" | "fr" {
  const code = (raw || "").trim().toLowerCase().slice(0, 2);
  if (code === "ca" || code === "en" || code === "fr") return code;
  return "es";
}

function channelIdForType(rawType: string): string {
  switch (rawType.trim().toLowerCase()) {
    case "message":
      return "ofiya_channel_messages";
    case "booking_request":
    case "booking_offer":
    case "booking_accepted":
    case "booking_cancelled":
    case "booking_completed":
    case "review":
    case "request":
    case "booking":
      return "ofiya_channel_requests";
    case "trial_reminder":
    case "payment_pending":
    case "payment_approved":
    case "subscription":
    case "first_100_seats_remaining":
      return "ofiya_channel_subscriptions";
    case "support_reply":
    case "support":
    case "ticket":
    case "dispute":
      return "ofiya_channel_support";
    case "error_admin_alert":
    case "error":
    case "admin_alert":
    case "update_available":
    case "system":
      return "ofiya_channel_alerts";
    default:
      return "ofiya_channel_marketing";
  }
}

function categoryForType(rawType: string): string {
  switch (channelIdForType(rawType)) {
    case "ofiya_channel_messages":
      return "messages";
    case "ofiya_channel_requests":
      return "bookings";
    case "ofiya_channel_subscriptions":
      return "subscriptions";
    case "ofiya_channel_support":
      return "support";
    case "ofiya_channel_alerts":
      return "alerts";
    default:
      return "marketing";
  }
}

function localizedFallbackText(
  type: string,
  lang: "es" | "ca" | "en" | "fr",
  isTest: boolean,
): { title: string; body: string } {
  if (isTest) {
    switch (lang) {
      case "ca":
        return {
          title: "OfiYa • Notificació de prova",
          body: "El canal FCM i les notificacions del dispositiu estan actius.",
        };
      case "en":
        return {
          title: "OfiYa • Test notification",
          body: "FCM delivery and device notifications are working.",
        };
      case "fr":
        return {
          title: "OfiYa • Notification de test",
          body: "La réception FCM et les alertes de l'appareil sont actives.",
        };
      default:
        return {
          title: "OfiYa • Notificación de prueba",
          body: "El canal FCM y las alertas de este dispositivo funcionan correctamente.",
        };
    }
  }

  const normalized = type.trim().toLowerCase();
  const dict: Record<string, Record<"es" | "ca" | "en" | "fr", { title: string; body: string }>> = {
    message: {
      es: { title: "Nuevo mensaje en OfiYa", body: "Tienes un mensaje nuevo en tu conversación." },
      ca: { title: "Nou missatge a OfiYa", body: "Tens un missatge nou a la teva conversa." },
      en: { title: "New message on OfiYa", body: "You have a new message in your chat." },
      fr: { title: "Nouveau message sur OfiYa", body: "Vous avez reçu un nouveau message." },
    },
    booking_request: {
      es: { title: "Nueva solicitud de servicio", body: "Un cliente ha enviado una nueva solicitud." },
      ca: { title: "Nova sol·licitud de servei", body: "Un client ha enviat una nova sol·licitud." },
      en: { title: "New service request", body: "A customer sent you a new request." },
      fr: { title: "Nouvelle demande de service", body: "Un client vous a envoyé une demande." },
    },
    first_100_seats_remaining: {
      es: { title: "Plazas Primeros 100 OfiYa", body: "Quedan pocas plazas de lanzamiento para profesionales." },
      ca: { title: "Places Primers 100 OfiYa", body: "Queden poques places de llançament per a professionals." },
      en: { title: "OfiYa First-100 spots", body: "Limited launch spots left for craftsmen." },
      fr: { title: "Places Premiers 100 OfiYa", body: "Il reste peu de places de lancement pour les pros." },
    },
  };

  const entry = dict[normalized]?.[lang];
  if (entry) return entry;

  switch (lang) {
    case "ca":
      return { title: "OfiYa", body: "Tens una nova notificació a OfiYa." };
    case "en":
      return { title: "OfiYa", body: "You have a new notification on OfiYa." };
    case "fr":
      return { title: "OfiYa", body: "Vous avez une nouvelle notification sur OfiYa." };
    default:
      return { title: "OfiYa", body: "Tienes una nueva notificación en OfiYa." };
  }
}

function resolveCopyForLocale(
  payload: PushRequestPayload,
  lang: "es" | "ca" | "en" | "fr",
  isTest: boolean,
): { title: string; body: string } {
  const titleByLang = {
    es: payload.title_es || payload.title,
    ca: payload.title_ca || payload.title,
    en: payload.title_en || payload.title,
    fr: payload.title_fr || payload.title,
  };
  const bodyByLang = {
    es: payload.body_es || payload.body,
    ca: payload.body_ca || payload.body,
    en: payload.body_en || payload.body,
    fr: payload.body_fr || payload.body,
  };
  const fallback = localizedFallbackText(payload.type || "system", lang, isTest);
  const title = (titleByLang[lang] || titleByLang.es || fallback.title).trim().slice(0, 120);
  const body = (bodyByLang[lang] || bodyByLang.es || fallback.body).trim().slice(0, 240);
  return { title, body };
}

function base64UrlEncode(input: Uint8Array | string): string {
  const bytes = typeof input === "string" ? new TextEncoder().encode(input) : input;
  let binary = "";
  for (const b of bytes) binary += String.fromCharCode(b);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function pemToDer(pem: string): ArrayBuffer {
  const stripped = pem
    .replace(/-----BEGIN PRIVATE KEY-----/g, "")
    .replace(/-----END PRIVATE KEY-----/g, "")
    .replace(/\s+/g, "");
  const bin = atob(stripped);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return bytes.buffer;
}

async function getGoogleAccessToken(sa: ServiceAccount): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  const header = base64UrlEncode(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claim = base64UrlEncode(
    JSON.stringify({
      iss: sa.client_email,
      scope: "https://www.googleapis.com/auth/firebase.messaging",
      aud: "https://oauth2.googleapis.com/token",
      iat: now,
      exp: now + 3600,
    }),
  );
  const unsigned = `${header}.${claim}`;
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToDer(sa.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const signature = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    key,
    new TextEncoder().encode(unsigned),
  );
  const assertion = `${unsigned}.${base64UrlEncode(new Uint8Array(signature))}`;

  const tokenRes = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });
  if (!tokenRes.ok) {
    throw new Error(`OAuth2 token exchange failed: HTTP ${tokenRes.status}`);
  }
  const data = await tokenRes.json();
  return data.access_token as string;
}

serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { status: 200, headers: CORS_HEADERS });
  }
  if (req.method !== "POST") {
    return new Response(JSON.stringify({ error: "Method not allowed" }), {
      status: 405,
      headers: CORS_HEADERS,
    });
  }

  const rawSa = Deno.env.get("FCM_SERVICE_ACCOUNT_JSON");
  if (!rawSa) {
    return new Response(
      JSON.stringify({ error: "FCM_SERVICE_ACCOUNT_JSON secret is not configured" }),
      { status: 500, headers: CORS_HEADERS },
    );
  }

  try {
    const sa = JSON.parse(rawSa) as ServiceAccount;
    const payload = (await req.json()) as PushRequestPayload;
    const rawType = (payload.type || "system").trim().toLowerCase();
    const safeType = SUPPORTED_TYPES.has(rawType) ? rawType : "system";
    const isTest = Boolean(payload.isTest || payload.is_test);
    const defaultLang = normalizeLang(payload.language || payload.locale);

    const targetsMap = new Map<string, RecipientTarget>();
    const addToken = (token: string, userId?: string, locale?: string, role?: string, optOut?: boolean) => {
      const clean = token.trim();
      if (clean.length <= 10 || clean === "null") return;
      if (!targetsMap.has(clean)) {
        targetsMap.set(clean, {
          token: clean,
          userId,
          locale: normalizeLang(locale || defaultLang),
          role,
          optOut,
        });
      }
    };

    if (payload.token) addToken(payload.token, payload.userId || payload.user_id, defaultLang);
    if (Array.isArray(payload.tokens)) {
      payload.tokens.forEach((t) => typeof t === "string" && addToken(t, undefined, defaultLang));
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    const supabase = supabaseUrl && serviceKey
      ? createClient(supabaseUrl, serviceKey, { auth: { persistSession: false } })
      : null;

    if (supabase) {
      const targetUserIds = [
        ...(payload.userId ? [payload.userId] : []),
        ...(payload.user_id ? [payload.user_id] : []),
        ...(Array.isArray(payload.userIds) ? payload.userIds : []),
      ].filter((id) => typeof id === "string" && id.trim().length > 0);

      if (targetUserIds.length > 0) {
        const { data: tokenRows } = await supabase
          .from("device_tokens")
          .select("user_id, fcm_token, locale, is_active")
          .in("user_id", targetUserIds)
          .neq("is_active", false);

        const { data: profileRows } = await supabase
          .from("profiles")
          .select("id, role, language, notifications_opt_out")
          .in("id", targetUserIds);

        const profileById = new Map<string, { role?: string; language?: string; optOut?: boolean }>();
        (profileRows || []).forEach((p: Record<string, unknown>) => {
          profileById.set(String(p.id), {
            role: typeof p.role === "string" ? p.role : undefined,
            language: typeof p.language === "string" ? p.language : undefined,
            optOut: Boolean(p.notifications_opt_out),
          });
        });

        (tokenRows || []).forEach((row: Record<string, unknown>) => {
          const uid = typeof row.user_id === "string" ? row.user_id : undefined;
          const tok = typeof row.fcm_token === "string" ? row.fcm_token : "";
          const prof = uid ? profileById.get(uid) : undefined;
          const loc = (typeof row.locale === "string" && row.locale) || prof?.language || defaultLang;
          addToken(tok, uid, loc, prof?.role, prof?.optOut);
        });
      } else if (payload.audience && targetsMap.size === 0) {
        let profileQuery = supabase
          .from("profiles")
          .select("id, role, city, language, notifications_opt_out");

        if (payload.audience === "client" || payload.audience === "clients") {
          profileQuery = profileQuery.eq("role", "client");
        } else if (payload.audience === "craftsman" || payload.audience === "craftsmen") {
          profileQuery = profileQuery.eq("role", "craftsman");
        } else if (payload.audience === "admin") {
          profileQuery = profileQuery.eq("role", "admin");
        }
        if (payload.city && payload.city.trim()) {
          profileQuery = profileQuery.ilike("city", `%${payload.city.trim()}%`);
        }

        const { data: profiles } = await profileQuery.limit(500);
        const ids = (profiles || []).map((p: Record<string, unknown>) => String(p.id));
        if (ids.length > 0) {
          const { data: tokenRows } = await supabase
            .from("device_tokens")
            .select("user_id, fcm_token, locale, is_active")
            .in("user_id", ids)
            .neq("is_active", false);

          const profileById = new Map<string, { role?: string; language?: string; optOut?: boolean }>();
          (profiles || []).forEach((p: Record<string, unknown>) => {
            profileById.set(String(p.id), {
              role: typeof p.role === "string" ? p.role : undefined,
              language: typeof p.language === "string" ? p.language : undefined,
              optOut: Boolean(p.notifications_opt_out),
            });
          });

          (tokenRows || []).forEach((row: Record<string, unknown>) => {
            const uid = typeof row.user_id === "string" ? row.user_id : undefined;
            const tok = typeof row.fcm_token === "string" ? row.fcm_token : "";
            const prof = uid ? profileById.get(uid) : undefined;
            const loc = (typeof row.locale === "string" && row.locale) || prof?.language || defaultLang;
            addToken(tok, uid, loc, prof?.role, prof?.optOut);
          });
        }
      }
    }

    const filteredTargets = Array.from(targetsMap.values()).filter((t) => {
      if (!isTest && t.optOut) return false;
      if (safeType === "first_100_seats_remaining" && t.role && t.role !== "craftsman") return false;
      return true;
    });

    if (filteredTargets.length === 0) {
      return new Response(
        JSON.stringify({ sent: 0, total: 0, reason: "no_active_device_tokens" }),
        { status: 200, headers: CORS_HEADERS },
      );
    }

    const accessToken = await getGoogleAccessToken(sa);
    const fcmUrl = `https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`;
    const channelId = channelIdForType(safeType);
    const category = categoryForType(safeType);
    const visibility = payload.hideOnLockScreen !== false ? "PRIVATE" : "PUBLIC";
    const requestId = String(payload.requestId || payload.request_id || payload.targetId || payload.target_id || "");
    const craftsmanId = String(payload.craftsmanId || payload.craftsman_id || "");

    const staleTokens: string[] = [];
    const results = await Promise.all(
      filteredTargets.map(async (target) => {
        const copy = resolveCopyForLocale(payload, normalizeLang(target.locale), isTest);
        const res = await fetch(fcmUrl, {
          method: "POST",
          headers: {
            Authorization: `Bearer ${accessToken}`,
            "Content-Type": "application/json",
          },
          body: JSON.stringify({
            message: {
              token: target.token,
              notification: {
                title: copy.title,
                body: copy.body,
              },
              data: {
                type: safeType,
                category,
                request_id: requestId,
                target_id: requestId,
                craftsman_id: craftsmanId,
                deep_link: String(payload.deepLink || payload.deep_link || ""),
                locale: target.locale,
                is_test: isTest ? "true" : "false",
                title: copy.title,
                body: copy.body,
              },
              android: {
                priority: category === "marketing" ? "NORMAL" : "HIGH",
                notification: {
                  channel_id: channelId,
                  visibility,
                },
              },
            },
          }),
        });
        if (!res.ok && (res.status === 404 || res.status === 410)) {
          staleTokens.push(target.token);
        }
        return { ok: res.ok, status: res.status };
      }),
    );

    if (supabase && staleTokens.length > 0) {
      await supabase
        .from("device_tokens")
        .update({ is_active: false })
        .in("fcm_token", staleTokens);
    }

    const sent = results.filter((r) => r.ok).length;
    return new Response(
      JSON.stringify({
        sent,
        total: filteredTargets.length,
        deactivatedStale: staleTokens.length,
        channelId,
        results,
      }),
      { status: 200, headers: CORS_HEADERS },
    );
  } catch (err) {
    return new Response(
      JSON.stringify({ error: err instanceof Error ? err.message : "Push failed" }),
      { status: 500, headers: CORS_HEADERS },
    );
  }
});
