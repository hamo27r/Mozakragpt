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

const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

function inviteCode(): string {
  const bytes = crypto.getRandomValues(new Uint8Array(6));
  return Array.from(bytes, (value) => value.toString(16).padStart(2, "0")).join("").toUpperCase();
}

async function sha256(value: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  return Array.from(new Uint8Array(digest), (byte) => byte.toString(16).padStart(2, "0")).join("");
}

function rpcError(error: { message?: string }) {
  const message = error.message ?? "";
  if (message.includes("GROUP_LIMIT_REACHED")) return json(429, { error: "You have reached the 20-study-group limit." });
  if (message.includes("GROUP_NOT_FOUND")) return json(404, { error: "Study group not found. Check the invite code." });
  if (message.includes("GROUP_FULL")) return json(409, { error: "This study group is full." });
  if (message.includes("OWNER_CANNOT_LEAVE")) return json(409, { error: "The group owner must close the group before leaving." });
  if (message.includes("NOT_GROUP_OWNER")) return json(403, { error: "Only the group owner can close this group." });
  if (message.includes("INVALID_INVITE_CODE")) return json(400, { error: "Enter the valid 12-character invite code." });
  if (message.includes("INVALID_GROUP_ID")) return json(400, { error: "Invalid study group." });
  if (message.includes("INVALID_GROUP_INPUT")) return json(400, { error: "Check the group name and description." });
  if (message.includes("NOT_GROUP_MEMBER")) return json(403, { error: "You must be an active group member to do that." });
  if (message.includes("INVALID_GROUP_POST")) return json(400, { error: "Check the post text and type." });
  if (message.includes("INVALID_POST_REPORT")) return json(400, { error: "Choose a valid report reason and keep details under 500 characters." });
  if (message.includes("GROUP_POST_NOT_FOUND")) return json(404, { error: "This post no longer exists." });
  if (message.includes("POST_ALREADY_REPORTED")) return json(409, { error: "You have already reported this post." });
  if (message.includes("CANNOT_REPORT_OWN_POST")) return json(400, { error: "You cannot report your own post." });
  if (message.includes("INVALID_GROUP_ACTIVITY")) return json(400, { error: "Unsupported study activity." });
  console.error("Study-group RPC failed:", message);
  return json(503, { error: "Study groups are temporarily unavailable. Try again later." });
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return json(405, { error: "Method not allowed." });

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!supabaseUrl || !anonKey || !serviceRoleKey) {
    return json(503, { error: "Study groups are not configured on the server yet." });
  }

  const authorization = req.headers.get("Authorization") ?? "";
  const token = authorization.replace(/^Bearer\s+/i, "").trim();
  if (!token || token === authorization) return json(401, { error: "Sign in to use study groups." });

  const authClient = createClient(supabaseUrl, anonKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
  const { data: userData, error: authError } = await authClient.auth.getUser(token);
  if (authError || !userData.user) return json(401, { error: "Your session is invalid or expired. Sign in again." });

  const contentLength = Number(req.headers.get("content-length") ?? "0");
  if (contentLength > 8_000) return json(413, { error: "The study-group request is too large." });

  let body: any;
  try {
    const raw = await req.text();
    if (raw.length > 8_000) return json(413, { error: "The study-group request is too large." });
    body = JSON.parse(raw);
  } catch {
    return json(400, { error: "Request body must be valid JSON." });
  }

  const admin = createClient(supabaseUrl, serviceRoleKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
  const userId = userData.user.id;
  const action = typeof body?.action === "string" ? body.action : "";

  switch (action) {
    case "create": {
      const name = typeof body?.name === "string" ? body.name.replace(/[\u0000-\u001f\u007f]/g, "").trim() : "";
      const description = typeof body?.description === "string"
        ? body.description.replace(/[\u0000-\u001f\u007f]/g, "").trim()
        : "";
      if (name.length < 3 || name.length > 60 || description.length > 300) {
        return json(400, { error: "Group name must be 3–60 characters and description at most 300." });
      }
      const code = inviteCode();
      const { data, error } = await admin.rpc("create_study_group_secure", {
        p_user_id: userId,
        p_name: name,
        p_description: description,
        p_invite_code_hash: await sha256(code),
      });
      if (error) return rpcError(error);
      return json(200, { ...data, inviteCode: code });
    }
    case "join": {
      const code = typeof body?.inviteCode === "string"
        ? body.inviteCode.replace(/\s/g, "").toUpperCase()
        : "";
      if (!/^[A-F0-9]{12}$/.test(code)) return json(400, { error: "Enter the 12-character invite code." });
      const { data, error } = await admin.rpc("join_study_group_secure", {
        p_user_id: userId,
        p_invite_code_hash: await sha256(code),
      });
      if (error) return rpcError(error);
      return json(200, data ?? { joined: false });
    }
    case "list": {
      const { data, error } = await admin.rpc("list_my_study_groups_secure", { p_user_id: userId });
      if (error) return rpcError(error);
      return json(200, data ?? { groups: [] });
    }
    case "leave":
    case "close": {
      const groupId = typeof body?.groupId === "string" ? body.groupId.trim() : "";
      if (!UUID_PATTERN.test(groupId)) return json(400, { error: "Invalid study group." });
      const functionName = action === "leave"
        ? "leave_study_group_secure"
        : "close_study_group_secure";
      const { data, error } = await admin.rpc(functionName, {
        p_user_id: userId,
        p_group_id: groupId,
      });
      if (error) return rpcError(error);
      return json(200, data ?? (action === "leave" ? { left: false } : { closed: true }));
    }
    case "posts_list": {
      const groupId = typeof body?.groupId === "string" ? body.groupId.trim() : "";
      if (!UUID_PATTERN.test(groupId)) return json(400, { error: "Invalid study group." });
      const { data, error } = await admin.rpc("list_group_posts_secure", {
        p_user_id: userId,
        p_group_id: groupId,
        p_limit: 30,
      });
      if (error) return rpcError(error);
      return json(200, data ?? { posts: [] });
    }
    case "posts_create": {
      const groupId = typeof body?.groupId === "string" ? body.groupId.trim() : "";
      const postBody = typeof body?.body === "string"
        ? body.body.replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]/g, "").trim()
        : "";
      const postType = body?.postType === "announcement" ? "announcement" : "note";
      if (!UUID_PATTERN.test(groupId)) return json(400, { error: "Invalid study group." });
      if (postBody.length < 1 || postBody.length > 4000) return json(400, { error: "Post must contain 1–4000 characters." });
      const { data, error } = await admin.rpc("create_group_post_secure", {
        p_user_id: userId,
        p_group_id: groupId,
        p_body: postBody,
        p_post_type: postType,
      });
      if (error) return rpcError(error);
      return json(200, data ?? { created: true });
    }
    case "posts_report": {
      const postId = typeof body?.postId === "string" ? body.postId.trim() : "";
      const reason = typeof body?.reason === "string" ? body.reason : "";
      const details = typeof body?.details === "string"
        ? body.details.replace(/[\\u0000-\\u001f\\u007f]/g, "").trim()
        : "";
      if (!UUID_PATTERN.test(postId)) return json(400, { error: "Invalid post." });
      if (!["spam", "harassment", "unsafe", "misinformation", "other"].includes(reason)) {
        return json(400, { error: "Choose a valid report reason." });
      }
      if (details.length > 500) return json(400, { error: "Report details must be 500 characters or fewer." });
      const { data, error } = await admin.rpc("report_group_post_secure", {
        p_reporter_id: userId,
        p_post_id: postId,
        p_reason: reason,
        p_details: details,
      });
      if (error) return rpcError(error);
      return json(200, data ?? { reported: true });
    }
    case "activity_record": {
      const groupId = typeof body?.groupId === "string" ? body.groupId.trim() : "";
      const activityType = typeof body?.activityType === "string" ? body.activityType : "";
      if (!UUID_PATTERN.test(groupId)) return json(400, { error: "Invalid study group." });
      if (!["quiz", "flashcard", "focus", "note", "planner", "lecture"].includes(activityType)) {
        return json(400, { error: "Unsupported study activity." });
      }
      const { data, error } = await admin.rpc("record_group_activity_secure", {
        p_user_id: userId,
        p_group_id: groupId,
        p_activity_type: activityType,
      });
      if (error) return rpcError(error);
      return json(200, data ?? { awarded: false });
    }
    case "leaderboard": {
      const groupId = typeof body?.groupId === "string" ? body.groupId.trim() : "";
      if (!UUID_PATTERN.test(groupId)) return json(400, { error: "Invalid study group." });
      const { data, error } = await admin.rpc("list_group_leaderboard_secure", {
        p_user_id: userId,
        p_group_id: groupId,
      });
      if (error) return rpcError(error);
      return json(200, data ?? { leaderboard: [] });
    }
    default:
      return json(400, { error: "Unsupported study-group action." });
  }
});
