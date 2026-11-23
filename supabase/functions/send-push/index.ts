// Función edge "send-push": envía una notificación FCM a los dispositivos registrados.
// La llaman pg_cron / pg_net con la cabecera x-cron-secret (nadie más puede usarla).
// Secretos necesarios (Edge Functions > Secrets): CRON_SECRET, FIREBASE_SERVICE_ACCOUNT (JSON).
// Desplegar con: supabase functions deploy send-push --no-verify-jwt
import { createClient } from "jsr:@supabase/supabase-js@2";

const SA = JSON.parse(Deno.env.get("FIREBASE_SERVICE_ACCOUNT") ?? "{}");

function b64(b: ArrayBuffer | Uint8Array) {
  return btoa(String.fromCharCode(...new Uint8Array(b)))
    .replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
}

function enc(o: unknown) {
  return b64(new TextEncoder().encode(JSON.stringify(o)));
}

// Token OAuth de la cuenta de servicio de Firebase (JWT firmado con RS256).
async function getToken() {
  const now = Math.floor(Date.now() / 1000);
  const h = enc({ alg: "RS256", typ: "JWT" });
  const c = enc({
    iss: SA.client_email,
    scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: "https://oauth2.googleapis.com/token",
    iat: now,
    exp: now + 3600,
  });
  const pem = SA.private_key.replace(/-----[^-]+-----/g, "").replace(/\s/g, "");
  const key = await crypto.subtle.importKey(
    "pkcs8",
    Uint8Array.from(atob(pem), (ch) => ch.charCodeAt(0)),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const sig = b64(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(h + "." + c)));
  const r = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: "grant_type=urn:ietf:params:oauth:grant-type:jwt-bearer&assertion=" + h + "." + c + "." + sig,
  });
  return (await r.json()).access_token;
}

Deno.serve(async (req) => {
  if (req.headers.get("x-cron-secret") !== Deno.env.get("CRON_SECRET")) {
    return new Response("unauthorized", { status: 401 });
  }
  const { title, body, token } = await req.json();
  const sb = createClient(Deno.env.get("SUPABASE_URL") ?? "", Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "");
  // Si llega 'token' (solo desde el servidor, con el secreto) se envía solo a ese dispositivo; si no, a todos.
  const data = token ? [{ token }] : (await sb.from("device_tokens").select("token")).data;
  const at = await getToken();
  const res: number[] = [];
  for (const t of data ?? []) {
    const r = await fetch("https://fcm.googleapis.com/v1/projects/" + SA.project_id + "/messages:send", {
      method: "POST",
      headers: { Authorization: "Bearer " + at, "Content-Type": "application/json" },
      body: JSON.stringify({ message: { token: t.token, notification: { title, body } } }),
    });
    res.push(r.status);
    // Token caducado o app desinstalada: se borra para no insistir.
    if (r.status === 404) await sb.from("device_tokens").delete().eq("token", t.token);
  }
  return Response.json(res);
});
