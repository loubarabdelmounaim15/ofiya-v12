// OfiYa v1.15.0 — Supabase Edge Function: send-push (FCM HTTP v1)
//
// Reads FCM_SERVICE_ACCOUNT_JSON strictly from Supabase Edge Function secrets.
// NEVER commit service account JSON or private keys to this repository.
//
// Setup:
//   supabase secrets set FCM_SERVICE_ACCOUNT_JSON='<contents of service-account.json>'
//   supabase functions deploy send-push
//
// Supported payload types: message | booking | ticket | error | admin_alert

import { serve } from "https://deno.land/std@0.224.0/http/server.ts";

interface PushRequestPayload {
  token?: string;
  tokens?: string[];
  type: "message" | "booking" | "ticket" | "error" | "admin_alert";
  targetId?: string;
  title: string;
  body: string;
  hideOnLockScreen?: boolean;
}

interface ServiceAccount {
  client_email: string;
  private_key: string;
  project_id: string;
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
  if (req.method !== "POST") {
    return new Response(JSON.stringify({ error: "Method not allowed" }), {
      status: 405,
      headers: { "Content-Type": "application/json" },
    });
  }

  const rawSa = Deno.env.get("FCM_SERVICE_ACCOUNT_JSON");
  if (!rawSa) {
    return new Response(
      JSON.stringify({ error: "FCM_SERVICE_ACCOUNT_JSON secret is not configured" }),
      { status: 500, headers: { "Content-Type": "application/json" } },
    );
  }

  try {
    const sa = JSON.parse(rawSa) as ServiceAccount;
    const payload = (await req.json()) as PushRequestPayload;
    const targets = [
      ...(payload.token ? [payload.token] : []),
      ...(Array.isArray(payload.tokens) ? payload.tokens : []),
    ].filter((t) => typeof t === "string" && t.trim().length > 10);

    if (targets.length === 0) {
      return new Response(JSON.stringify({ sent: 0, reason: "no_valid_tokens" }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      });
    }

    const accessToken = await getGoogleAccessToken(sa);
    const fcmUrl = `https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`;
    const visibility = payload.hideOnLockScreen !== false ? "PRIVATE" : "PUBLIC";

    const results = await Promise.all(
      targets.map(async (deviceToken) => {
        const res = await fetch(fcmUrl, {
          method: "POST",
          headers: {
            Authorization: `Bearer ${accessToken}`,
            "Content-Type": "application/json",
          },
          body: JSON.stringify({
            message: {
              token: deviceToken,
              notification: {
                title: String(payload.title || "OfiYa").slice(0, 120),
                body: String(payload.body || "Tienes una nueva notificación").slice(0, 240),
              },
              data: {
                type: String(payload.type || "message"),
                target_id: String(payload.targetId || ""),
              },
              android: {
                priority: "HIGH",
                notification: {
                  channel_id:
                    payload.type === "message"
                      ? "ofiya_messages"
                      : payload.type === "ticket" || payload.type === "error"
                      ? "ofiya_support"
                      : "ofiya_bookings",
                  visibility,
                },
              },
            },
          }),
        });
        return { ok: res.ok, status: res.status };
      }),
    );

    const sent = results.filter((r) => r.ok).length;
    return new Response(JSON.stringify({ sent, total: targets.length, results }), {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  } catch (err) {
    return new Response(
      JSON.stringify({ error: err instanceof Error ? err.message : "Push failed" }),
      { status: 500, headers: { "Content-Type": "application/json" } },
    );
  }
});
