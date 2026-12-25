// OfiYa v1.19.0 — Canonical Supabase Edge Function: send-fcm-push (FCM HTTP v1)
//
// Security hardening (DEF-01, DEF-08):
//   - Requires Authorization: Bearer <JWT> on every POST.
//   - Rejects missing auth and anon-key-only callers with HTTP 401/403.
//   - Verifies caller identity via Supabase Auth:
//       * service_role (system/pg_net/webhook) -> allowed for all server paths
//       * admin user (profiles.role == 'admin') -> allowed for campaigns/tests/targeted pushes
//       * authenticated client/craftsman -> allowed ONLY for:
//           (a) self-test push (isTest=true, target user_id === caller.id)
//           (b) participant booking/message/review notification to a SINGLE peer linked by job_requests
//   - Applies audience + city + trade filters when targeting segments.
//   - Reads FCM_SERVICE_ACCOUNT_JSON secret ONLY for FCM OAuth2 (never legacy Server Key).
//
// Setup & Deploy:
//   supabase secrets set FCM_SERVICE_ACCOUNT_JSON='<contents of service-account.json>'
//   supabase functions deploy send-fcm-push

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

const PARTICIPANT_ALLOWED_TYPES = new Set([
  "message",
  "booking_request",
  "booking_offer",
  "booking_accepted",
  "booking_cancelled",
  "booking_completed",
  "review",
  "request",
  "booking",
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

function jsonResponse(body: Record<string, unknown>, status: number): Response {
  return new Response(JSON.stringify(body), { status, headers: CORS_HEADERS });
}

function normalizeLang(raw?: string | null): "es" | "ca" | "en" | "fr" {
  const code = (raw || "").trim().toLowerCase().slice(0, 2);
  if (code === "ca" || code === "en" || code === "fr") return code;
  return "es";
}

function decodeJwtPayload(token: string): Record<string, unknown> | null {
  try {
    const parts = token.split(".");
    if (parts.length !== 3) return null;
    const b64 = parts[1].replace(/-/g, "+").replace(/_/g, "/");
    const padded = b64 + "=".repeat((4 - (b64.length % 4)) % 4);
    return JSON.parse(atob(padded)) as Record<string, unknown>;
  } catch {
    return null;
  }
}

function extractBearerToken(req: Request): string {
  const header = req.headers.get("authorization") || req.headers.get("Authorization") || "";
  if (!header.toLowerCase().startsWith("bearer ")) return "";
  return header.slice(7).trim();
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

function matchesTradeFilter(row: Record<string, unknown>, normalizedTrade: string): boolean {
  if (!normalizedTrade) return true;
  const direct = String(row.trade || "").trim().toLowerCase();
  if (direct && (direct === normalizedTrade || direct.includes(normalizedTrade))) return true;
  const tradeIds = row.trade_ids;
  if (Array.isArray(tradeIds)) {
    return tradeIds.some((t) => String(t || "").trim().toLowerCase().includes(normalizedTrade));
  }
  return false;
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
    return jsonResponse({ error: "Method not allowed" }, 405);
  }

  // DEF-01: Mandatory caller authentication & authorization
  const bearer = extractBearerToken(req);
  if (!bearer) {
    return jsonResponse({ error: "Missing bearer token" }, 401);
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL") || "";
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") || "";
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY") || "";
  const rawSa = Deno.env.get("FCM_SERVICE_ACCOUNT_JSON") || "";

  if (!supabaseUrl || !serviceKey) {
    return jsonResponse({ error: "Server configuration missing" }, 500);
  }

  // Explicitly reject anon-key-only callers
  if (anonKey && bearer === anonKey) {
    return jsonResponse({ error: "Anon callers are not allowed" }, 401);
  }
  const jwtClaims = decodeJwtPayload(bearer);
  if (jwtClaims && String(jwtClaims.role || "").toLowerCase() === "anon") {
    return jsonResponse({ error: "Anon JWT is not allowed" }, 401);
  }

  const isServiceRoleCaller =
    bearer === serviceKey ||
    (jwtClaims !== null && String(jwtClaims.role || "").toLowerCase() === "service_role" && !jwtClaims.sub);

  const supabase = createClient(supabaseUrl, serviceKey, {
    auth: { persistSession: false },
  });

  let callerUserId = "";
  let callerRole = "";
  let isAdminCaller = false;

  if (!isServiceRoleCaller) {
    const { data: userData, error: userErr } = await supabase.auth.getUser(bearer);
    if (userErr || !userData?.user?.id) {
      return jsonResponse({ error: "Invalid or expired user JWT" }, 401);
    }
    callerUserId = userData.user.id;
    const { data: callerProfile } = await supabase
      .from("profiles")
      .select("role")
      .eq("id", callerUserId)
      .maybeSingle();
    callerRole = String(callerProfile?.role || "client").trim().toLowerCase();
    isAdminCaller = callerRole === "admin";
  }

  if (!rawSa) {
    return jsonResponse({ error: "FCM_SERVICE_ACCOUNT_JSON secret is not configured" }, 500);
  }

  try {
    const sa = JSON.parse(rawSa) as ServiceAccount;
    const payload = (await req.json()) as PushRequestPayload;
    const rawType = (payload.type || "system").trim().toLowerCase();
    const safeType = SUPPORTED_TYPES.has(rawType) ? rawType : "system";
    const isTest = Boolean(payload.isTest || payload.is_test);
    const defaultLang = normalizeLang(payload.language || payload.locale);

    const requestedUserIds = Array.from(
      new Set(
        [
          ...(payload.userId ? [payload.userId] : []),
          ...(payload.user_id ? [payload.user_id] : []),
          ...(Array.isArray(payload.userIds) ? payload.userIds : []),
        ]
          .filter((id) => typeof id === "string" && id.trim().length > 0)
          .map((id) => id.trim()),
      ),
    );

    const requestId = String(
      payload.requestId || payload.request_id || payload.targetId || payload.target_id || "",
    ).trim();

    // Non-admin/non-service callers are strictly scoped
    if (!isServiceRoleCaller && !isAdminCaller) {
      if (payload.audience || (Array.isArray(payload.tokens) && payload.tokens.length > 0)) {
        return jsonResponse({ error: "Forbidden: audience broadcast requires admin" }, 403);
      }

      if (isTest) {
        // Self-test push: caller may only target their own userId
        if (requestedUserIds.length !== 1 || requestedUserIds[0] !== callerUserId) {
          return jsonResponse({ error: "Forbidden: test push can only target caller" }, 403);
        }
      } else {
        // Legitimate participant path: single peer linked via job_requests / service_requests
        if (
          !PARTICIPANT_ALLOWED_TYPES.has(safeType) ||
          requestedUserIds.length !== 1 ||
          !requestId
        ) {
          return jsonResponse({ error: "Forbidden: insufficient permissions for push type" }, 403);
        }
        const peerId = requestedUserIds[0];
        if (peerId === callerUserId) {
          return jsonResponse({ error: "Forbidden: invalid peer target" }, 403);
        }
        const { data: reqRow } = await supabase
          .from("job_requests")
          .select("id, client_id, craftsman_id")
          .eq("id", requestId)
          .maybeSingle();

        const isLinked =
          reqRow &&
          ((reqRow.client_id === callerUserId && reqRow.craftsman_id === peerId) ||
            (reqRow.craftsman_id === callerUserId && reqRow.client_id === peerId));

        if (!isLinked) {
          return jsonResponse({ error: "Forbidden: caller is not a participant of this booking" }, 403);
        }
      }
    }

    const targetsMap = new Map<string, RecipientTarget>();
    const addToken = (
      token: string,
      userId?: string,
      locale?: string,
      role?: string,
      optOut?: boolean,
    ) => {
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

    if (payload.token && (isServiceRoleCaller || isAdminCaller || isTest)) {
      addToken(payload.token, requestedUserIds[0] || callerUserId || undefined, defaultLang);
    }
    if ((isServiceRoleCaller || isAdminCaller) && Array.isArray(payload.tokens)) {
      payload.tokens.forEach((t) => typeof t === "string" && addToken(t, undefined, defaultLang));
    }

    if (requestedUserIds.length > 0) {
      const { data: tokenRows } = await supabase
        .from("device_tokens")
        .select("user_id, fcm_token, locale, is_active")
        .in("user_id", requestedUserIds)
        .neq("is_active", false);

      const { data: profileRows } = await supabase
        .from("profiles")
        .select("id, role, language, notifications_opt_out")
        .in("id", requestedUserIds);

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

      const tradeFilter = (payload.trade || "").trim().toLowerCase();
      if (tradeFilter) {
        // Trade filter applies to professionals/craftsmen
        profileQuery = profileQuery.eq("role", "craftsman");
      } else if (payload.audience === "client" || payload.audience === "clients") {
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
      let ids = (profiles || []).map((p: Record<string, unknown>) => String(p.id));

      // DEF-08: Apply trade filter against professionals table when specified
      if (tradeFilter && ids.length > 0) {
        const { data: proRows } = await supabase
          .from("professionals")
          .select("id, user_id, trade, trade_ids")
          .in("id", ids);

        const allowedProIds = new Set<string>();
        (proRows || []).forEach((pro: Record<string, unknown>) => {
          if (matchesTradeFilter(pro, tradeFilter)) {
            if (pro.id) allowedProIds.add(String(pro.id));
            if (pro.user_id) allowedProIds.add(String(pro.user_id));
          }
        });
        ids = ids.filter((id) => allowedProIds.has(id));
      }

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

    const filteredTargets = Array.from(targetsMap.values()).filter((t) => {
      if (!isTest && t.optOut) return false;
      if (safeType === "first_100_seats_remaining" && t.role && t.role !== "craftsman") return false;
      return true;
    });

    if (filteredTargets.length === 0) {
      return jsonResponse({ sent: 0, total: 0, reason: "no_active_device_tokens" }, 200);
    }

    const accessToken = await getGoogleAccessToken(sa);
    const fcmUrl = `https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`;
    const channelId = channelIdForType(safeType);
    const category = categoryForType(safeType);
    const visibility = payload.hideOnLockScreen !== false ? "PRIVATE" : "PUBLIC";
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

    if (staleTokens.length > 0) {
      await supabase
        .from("device_tokens")
        .update({ is_active: false })
        .in("fcm_token", staleTokens);
    }

    const sent = results.filter((r) => r.ok).length;
    return jsonResponse(
      {
        sent,
        total: filteredTargets.length,
        deactivatedStale: staleTokens.length,
        channelId,
        results,
      },
      200,
    );
  } catch (err) {
    return jsonResponse(
      { error: err instanceof Error ? err.message : "Push failed" },
      500,
    );
  }
});
