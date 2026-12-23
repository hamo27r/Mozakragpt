import { HttpsError } from "firebase-functions/v2/https";

export function validateGroupName(value: unknown): string {
  if (typeof value !== "string") throw new HttpsError("invalid-argument", "Group name is required.");
  const name = value.replace(/[\u0000-\u001f\u007f]/g, "").trim();
  if (name.length < 3 || name.length > 60) {
    throw new HttpsError("invalid-argument", "Group name must contain 3 to 60 characters.");
  }
  return name;
}

export function validateGroupDescription(value: unknown): string {
  if (value === undefined || value === null) return "";
  if (typeof value !== "string") throw new HttpsError("invalid-argument", "Invalid group description.");
  const description = value.replace(/[\u0000-\u001f\u007f]/g, "").trim();
  if (description.length > 300) throw new HttpsError("invalid-argument", "Group description is too long.");
  return description;
}

export function normalizeInviteCode(value: unknown): string {
  if (typeof value !== "string") throw new HttpsError("invalid-argument", "Invite code is required.");
  const code = value.replace(/\s/g, "").toUpperCase();
  if (!/^[A-F0-9]{12}$/.test(code)) throw new HttpsError("invalid-argument", "Invalid invite code.");
  return code;
}

