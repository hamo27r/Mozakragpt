import { createClient } from "https://esm.sh/@supabase/supabase-js@2.49.8";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};
const json = (status: number, body: Record<string, unknown>) =>
  new Response(JSON.stringify(body), { status, headers: { ...corsHeaders, "Content-Type": "application/json" } });

async function sha256(value: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  return Array.from(new Uint8Array(digest), (byte) => byte.toString(16).padStart(2, "0")).join("");
}
function newCode(): string {
  // The database constraint and migration require exactly 12 uppercase hexadecimal characters.
  const bytes = crypto.getRandomValues(new Uint8Array(6));
  return Array.from(bytes, (value) => value.toString(16).padStart(2, "0")).join("").toUpperCase();
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return json(405, { error: "Method not allowed." });

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!supabaseUrl || !anonKey || !serviceRoleKey) return json(503, { error: "Referral service is not configured." });

  const authorization = req.headers.get("Authorization") ?? "";
  const token = authorization.replace(/^Bearer\\s+/i, "").trim();
  if (!token || token === authorization) return json(401, { error: "Sign in to use referrals." });

  const authClient = createClient(supabaseUrl, anonKey, { auth: { persistSession: false, autoRefreshToken: false } });
  const { data: userData, error: authError } = await authClient.auth.getUser(token);
  if (authError || !userData.user) return json(401, { error: "Your session is invalid or expired." });

  const raw = await req.text();
  if (raw.length > 2_000) return json(413, { error: "Referral request is too large." });
  let body: Record<string, unknown>;
  try { body = JSON.parse(raw); } catch { return json(400, { error: "Request body must be valid JSON." }); }

  const admin = createClient(supabaseUrl, serviceRoleKey, { auth: { persistSession: false, autoRefreshToken: false } });
  const userId = userData.user.id;
  const action = typeof body.action === "string" ? body.action : "";

  if (action === "get" || action === "create") {
    const { data: current, error: readError } = await admin.rpc("get_ambassador_invite_secure", { p_user_id: userId });
    if (readError) {
      console.error("Referral invite lookup failed:", readError.message);
      return json(503, { error: "Could not load your invite code." });
    }
    if (current) return json(200, { invite: current });
    if (action === "get") return json(200, { invite: null });

    const code = newCode();
    const { data, error } = await admin.rpc("create_ambassador_invite_secure", {
      p_user_id: userId,
      p_code: code,
      p_code_hash: await sha256(code),
    });
    if (error) {
      console.error("Referral invite creation failed:", error.message);
      return json(503, { error: "Could not create your invite code." });
    }
    return json(200, { invite: data });
  }

  if (action === "redeem") {
    const code = typeof body.code === "string" ? body.code.replace(/\\s/g, "").toUpperCase() : "";
    if (!/^[A-F0-9]{12}$/.test(code)) return json(400, { error: "Enter a valid 12-character invite code." });
    const { data, error } = await admin.rpc("redeem_ambassador_invite_secure", {
      p_referred_user_id: userId,
      p_code_hash: await sha256(code),
    });
    if (error) {
      const message = error.message ?? "";
      if (message.includes("AMBASSADOR_INVITE_NOT_FOUND")) return json(404, { error: "Invite code not found or inactive." });
      if (message.includes("AMBASSADOR_SELF_REFERRAL")) return json(400, { error: "You cannot redeem your own invite code." });
      if (message.includes("AMBASSADOR_ALREADY_REDEEMED")) return json(409, { error: "Your account has already redeemed an invite code." });
      if (message.includes("INVALID_AMBASSADOR_INVITE")) return json(400, { error: "Invalid invite code." });
      console.error("Referral redemption failed:", message);
      return json(503, { error: "Could not redeem this invite code." });
    }
    return json(200, data ?? { redeemed: true });
  }

  return json(400, { error: "Unsupported referral action." });
});
