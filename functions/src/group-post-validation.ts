const GROUP_ID = /^[A-Za-z0-9]{20}$/;
const POST_ID = /^[A-Za-z0-9]{20}$/;

export function validateGroupPostInput(data: unknown): {
  groupId: string; title: string; body: string; kind: "note" | "announcement";
} {
  if (!data || typeof data !== "object" || Array.isArray(data)) throw new Error("Invalid post.");
  const value = data as Record<string, unknown>;
  const groupId = typeof value.groupId === "string" ? value.groupId : "";
  const title = typeof value.title === "string"
    ? value.title.replace(/[\u0000-\u001f\u007f]/g, "").trim() : "";
  const body = typeof value.body === "string"
    ? value.body.replace(/[\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f]/g, "").trim() : "";
  const kind = value.kind === "announcement" ? "announcement" : value.kind === "note" ? "note" : null;
  if (!GROUP_ID.test(groupId)) throw new Error("Invalid study group.");
  if (title.length < 3 || title.length > 100) throw new Error("Post title must contain 3 to 100 characters.");
  if (body.length < 1 || body.length > 2_000) throw new Error("Post text must contain 1 to 2,000 characters.");
  if (/https?:\/\//i.test(body)) throw new Error("External links are not allowed in group posts.");
  if (!kind) throw new Error("Invalid post type.");
  return { groupId, title, body, kind };
}

export function validateGroupPostReference(groupId: unknown, postId: unknown): {
  groupId: string; postId: string;
} {
  if (typeof groupId !== "string" || !GROUP_ID.test(groupId) ||
      typeof postId !== "string" || !POST_ID.test(postId)) {
    throw new Error("Invalid group post reference.");
  }
  return { groupId, postId };
}
