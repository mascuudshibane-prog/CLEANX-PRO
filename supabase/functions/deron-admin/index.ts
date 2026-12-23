import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "npm:@supabase/supabase-js@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};
const json = (body: unknown, status = 200) => new Response(JSON.stringify(body), {
  status, headers: { ...cors, "Content-Type": "application/json" },
});

function b64url(value: Uint8Array | string) {
  const bytes = typeof value === "string" ? new TextEncoder().encode(value) : value;
  let binary = "";
  bytes.forEach((b) => binary += String.fromCharCode(b));
  return btoa(binary).replaceAll("+", "-").replaceAll("/", "_").replace(/=+$/, "");
}
async function googleAccessToken(sa: Record<string, string>) {
  const now = Math.floor(Date.now() / 1000);
  const head = b64url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const body = b64url(JSON.stringify({
    iss: sa.client_email,
    scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: sa.token_uri,
    iat: now,
    exp: now + 3500,
  }));
  const pem = sa.private_key.replace(/-----BEGIN PRIVATE KEY-----|-----END PRIVATE KEY-----|\s/g, "");
  const der = Uint8Array.from(atob(pem), (c) => c.charCodeAt(0));
  const key = await crypto.subtle.importKey("pkcs8", der, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"]);
  const unsigned = head + "." + body;
  const sig = new Uint8Array(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(unsigned)));
  const assertion = unsigned + "." + b64url(sig);
  const response = await fetch(sa.token_uri, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion }),
  });
  if (!response.ok) throw new Error("Google OAuth token request failed");
  return (await response.json()).access_token as string;
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);

  const url = Deno.env.get("SUPABASE_URL")!;
  const anon = Deno.env.get("SUPABASE_ANON_KEY")!;
  const service = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
  const authHeader = req.headers.get("Authorization") ?? "";
  const caller = createClient(url, anon, { global: { headers: { Authorization: authHeader } } });
  const adminDb = createClient(url, service);
  const { data: authData, error: authError } = await caller.auth.getUser();
  const user = authData.user;
  if (authError || !user) return json({ error: "Sign in required" }, 401);

  const input = await req.json().catch(() => ({}));
  if (input.action === "bootstrap_admin") {
    const allowedEmail = (Deno.env.get("DERON_ADMIN_EMAIL") ?? "").trim().toLowerCase();
    if (!allowedEmail || (user.email ?? "").toLowerCase() !== allowedEmail) {
      return json({ error: "This account is not the configured DERON admin" }, 403);
    }
    const { error } = await adminDb.from("profiles").upsert({
      id: user.id, display_name: user.user_metadata?.name ?? "DERON Admin", role: "admin",
    });
    if (error) return json({ error: error.message }, 400);
    return json({ success: true, role: "admin" });
  }

  const { data: profile } = await adminDb.from("profiles").select("role").eq("id", user.id).maybeSingle();
  if (profile?.role !== "admin") return json({ error: "Admin permission required" }, 403);

  if (input.action === "maintenance") {
    const enabled = Boolean(input.enabled);
    const message = input.message && typeof input.message === "object" ? input.message : {};
    const { error } = await adminDb.from("app_config").update({
      maintenance_enabled: enabled, maintenance_message: message,
      updated_at: new Date().toISOString(), updated_by: user.id,
    }).eq("id", 1);
    if (error) return json({ error: error.message }, 400);
    return json({ success: true, maintenance_enabled: enabled });
  }

  if (input.action === "broadcast") {
    const title = input.title;
    const body = input.body;
    if (!title || !body) return json({ error: "title and body are required" }, 400);
    const targetUser = typeof input.user_id === "string" ? input.user_id : null;
    const { data: notification, error } = await adminDb.from("notifications").insert({
      user_id: targetUser, title, body, data: input.data ?? {}, created_by: user.id,
    }).select("id").single();
    if (error) return json({ error: error.message }, 400);

    let sent = 0, failed = 0;
    const serviceAccountText = Deno.env.get("FIREBASE_SERVICE_ACCOUNT_JSON");
    if (serviceAccountText) {
      try {
        const sa = JSON.parse(serviceAccountText);
        const accessToken = await googleAccessToken(sa);
        let query = adminDb.from("user_devices").select("fcm_token");
        if (targetUser) query = query.eq("user_id", targetUser);
        const { data: devices, error: deviceError } = await query;
        if (deviceError) throw deviceError;
        for (const device of devices ?? []) {
          const lang = "en";
          const localizedTitle = typeof title === "string" ? title : title[lang] ?? title.en ?? "DERON";
          const localizedBody = typeof body === "string" ? body : body[lang] ?? body.en ?? "";
          const response = await fetch(`https://fcm.googleapis.com/v1/projects/${sa.project_id}/messages:send`, {
            method: "POST",
            headers: { Authorization: `Bearer ${accessToken}`, "Content-Type": "application/json" },
            body: JSON.stringify({ message: {
              token: device.fcm_token,
              notification: { title: localizedTitle, body: localizedBody },
              data: Object.fromEntries(Object.entries(input.data ?? {}).map(([k, v]) => [k, String(v)])),
            } }),
          });
          if (response.ok) sent++; else failed++;
        }
      } catch (_error) {
        return json({ success: true, notification_id: notification.id, push_configured: false,
          message: "Saved in the notification database. Configure Firebase service credentials to send device push notifications." });
      }
    }
    return json({ success: true, notification_id: notification.id, push_configured: Boolean(serviceAccountText), sent, failed });
  }

  return json({ error: "Unknown action" }, 400);
});
