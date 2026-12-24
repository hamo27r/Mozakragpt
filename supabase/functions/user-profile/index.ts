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

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return json(405, { error: "Method not allowed." });

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!supabaseUrl || !anonKey || !serviceRoleKey) {
    return json(503, { error: "Profile service is not configured." });
  }

  const authorization = req.headers.get("Authorization") ?? "";
  const token = authorization.replace(/^Bearer\s+/i, "").trim();
  if (!token || token === authorization) return json(401, { error: "Sign in to manage your profile." });

  const authClient = createClient(supabaseUrl, anonKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
  const { data: userData, error: authError } = await authClient.auth.getUser(token);
  if (authError || !userData.user) return json(401, { error: "Your session is invalid or expired." });

  const raw = await req.text();
  if (new TextEncoder().encode(raw).byteLength > 2_048) {
    return json(413, { error: "Profile request is too large." });
  }
  let body: Record<string, unknown>;
  try {
    body = JSON.parse(raw);
  } catch {
    return json(400, { error: "Request body must be valid JSON." });
  }

  const admin = createClient(supabaseUrl, serviceRoleKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
  const userId = userData.user.id;
  const action = typeof body.action === "string" ? body.action : "";

  if (action === "get") {
    const { data, error } = await admin.from("profiles")
      .select("display_name, avatar_path, created_at, updated_at")
      .eq("id", userId)
      .maybeSingle();
    if (error) {
      console.error("Profile read failed:", error.message);
      return json(503, { error: "Could not load your profile." });
    }
    return json(200, {
      profile: data ?? { display_name: "Student", avatar_path: null },
      isAnonymous: userData.user.is_anonymous === true,
    });
  }

  if (action === "update") {
    const displayName = typeof body.displayName === "string"
      ? body.displayName.replace(/[\u0000-\u001F\u007F]/g, "").trim()
      : "";
    if (displayName.length < 1 || displayName.length > 60) {
      return json(400, { error: "Display name must contain 1 to 60 characters." });
    }
    const { data, error } = await admin.from("profiles").upsert({
      id: userId,
      display_name: displayName,
      updated_at: new Date().toISOString(),
    }, { onConflict: "id" })
      .select("display_name, avatar_path, created_at, updated_at")
      .single();
    if (error) {
      console.error("Profile update failed:", error.message);
      return json(503, { error: "Could not save your profile." });
    }
    return json(200, { profile: data, isAnonymous: userData.user.is_anonymous === true });
  }

  return json(400, { error: "Unsupported profile action." });
});
