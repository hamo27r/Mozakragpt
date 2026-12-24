export function generateInviteCode(): string {
  const bytes = crypto.getRandomValues(new Uint8Array(6));
  return Array.from(bytes, (value) => value.toString(16).padStart(2, "0")).join("").toUpperCase();
}

export function normalizeInviteCode(value: unknown): string {
  if (typeof value !== "string") throw new Error("Invite code is required.");
  const code = value.replace(/\s/g, "").toUpperCase();
  if (!/^[A-F0-9]{12}$/.test(code)) throw new Error("Invite code must contain 12 hexadecimal characters.");
  return code;
}
