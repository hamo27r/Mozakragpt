export function normalizeAmbassadorCode(value: unknown): string {
  if (typeof value !== "string") throw new Error("Invitation code is required.");
  const code = value.replace(/\\s/g, "").toUpperCase();
  if (!/^[A-F0-9]{10}$/.test(code)) throw new Error("Invitation code must contain 10 letters or numbers.");
  return code;
}
