import { createClient } from "https://esm.sh/@supabase/supabase-js@2.49.8";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

const json = (status: number, body: Record<string, unknown>) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });

const MAX_PAYLOAD_BYTES = 5 * 1024 * 1024;
const BACKUP_FORMAT = "mozakra-local-backup";

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return json(405, { error: "Method not allowed." });

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!supabaseUrl || !anonKey || !serviceRoleKey) {
    return json(503, { error: "Cloud sync is not configured on the server." });
  }

  const authorization = req.headers.get("Authorization") ?? "";
  const token = authorization.replace(/^Bearer\s+/i, "").trim();
  if (!token || token === authorization) return json(401, { error: "Sign in to use cloud sync." });

  const authClient = createClient(supabaseUrl, anonKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
  const { data: userData, error: authError } = await authClient.auth.getUser(token);
  if (authError || !userData.user) return json(401, { error: "Your session is invalid or expired." });

  const contentLength = Number(req.headers.get("content-length") ?? "0");
  if (Number.isFinite(contentLength) && contentLength > MAX_PAYLOAD_BYTES + 16_384) {
    return json(413, { error: "The cloud backup exceeds the 5 MB sync limit." });
  }
  const raw = await req.text();
  if (new TextEncoder().encode(raw).byteLength > MAX_PAYLOAD_BYTES + 16_384) {
    return json(413, { error: "The cloud backup exceeds the 5 MB sync limit." });
  }

  let body: Record<string, unknown>;
  try {
    body = JSON.parse(raw);
  } catch {
    return json(400, { error: "Request body must be valid JSON." });
  }

  const action = typeof body.action === "string" ? body.action : "";
  const admin = createClient(supabaseUrl, serviceRoleKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
  const userId = userData.user.id;

  if (action === "push") {
    const payload = body.payload;
    if (!payload || typeof payload !== "object" || Array.isArray(payload)) {
      return json(400, { error: "A valid backup payload is required." });
    }
    const candidate = payload as Record<string, unknown>;
    if (candidate.format !== BACKUP_FORMAT || ![1, 2].includes(Number(candidate.formatVersion))) {
      return json(400, { error: "Unsupported Mozakra backup format." });
    }
    const payloadBytes = new TextEncoder().encode(JSON.stringify(payload)).byteLength;
    if (payloadBytes < 2 || payloadBytes > MAX_PAYLOAD_BYTES) {
      return json(413, { error: "The cloud backup exceeds the 5 MB sync limit." });
    }
    const { error } = await admin.from("user_study_data").upsert({
      user_id: userId,
      payload,
      format_version: Number(candidate.formatVersion),
      updated_at: new Date().toISOString(),
    }, { onConflict: "user_id" });
    if (error) {
      console.error("Cloud sync save failed:", error.message);
      return json(503, { error: "Could not save your cloud backup. Try again later." });
    }
    return json(200, { saved: true, updatedAt: new Date().toISOString() });
  }

  if (action === "pull") {
    const { data, error } = await admin.from("user_study_data")
      .select("payload, format_version, updated_at")
      .eq("user_id", userId)
      .maybeSingle();
    if (error) {
      console.error("Cloud sync read failed:", error.message);
      return json(503, { error: "Could not load your cloud backup. Try again later." });
    }
    if (!data) return json(200, { found: false });
    return json(200, {
      found: true,
      payload: data.payload,
      formatVersion: data.format_version,
      updatedAt: data.updated_at,
    });
  }

  if (action === "delete") {
    const { error } = await admin.from("user_study_data").delete().eq("user_id", userId);
    if (error) {
      console.error("Cloud sync delete failed:", error.message);
      return json(503, { error: "Could not delete your cloud backup. Try again later." });
    }
    return json(200, { deleted: true });
  }

  return json(400, { error: "Unsupported cloud-sync action." });
});
