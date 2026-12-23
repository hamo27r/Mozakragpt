const ALLOWED_STORES = new Set([
  "app_settings", "flashcard_review", "study_planner", "quiz_stats",
  "quiz_missed", "quiz_topic_stats", "focus_timer", "my_flashcards",
  "study_community", "study_notes", "academic_profile"
]);

export function validateStudySyncJson(value: unknown): string {
  if (typeof value !== "string" || Buffer.byteLength(value, "utf8") > 180 * 1024) {
    throw new Error("Study sync data must be text smaller than 180 KB.");
  }
  let parsed: unknown;
  try { parsed = JSON.parse(value); }
  catch { throw new Error("Study sync data is not valid JSON."); }

  if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
    throw new Error("Study sync payload must be an object.");
  }
  const root = parsed as Record<string, unknown>;
  if (root.format !== "mozakra-cloud-sync" || root.version !== 1 ||
      !root.stores || typeof root.stores !== "object" || Array.isArray(root.stores)) {
    throw new Error("Unsupported study sync format.");
  }
  const stores = root.stores as Record<string, unknown>;
  const names = Object.keys(stores);
  if (names.length > 12 || names.some(name => !ALLOWED_STORES.has(name))) {
    throw new Error("Study sync contains an unsupported data section.");
  }
  let entries = 0;
  for (const [storeName, rawStore] of Object.entries(stores)) {
    if (!rawStore || typeof rawStore !== "object" || Array.isArray(rawStore)) {
      throw new Error(`Invalid study data section: ${storeName}.`);
    }
    for (const [key, item] of Object.entries(rawStore as Record<string, unknown>)) {
      entries++;
      if (entries > 3000 || !key || key.length > 256) throw new Error("Too many or invalid study data entries.");
      const valid = typeof item === "string" || typeof item === "boolean" ||
        (typeof item === "number" && Number.isFinite(item)) ||
        (Array.isArray(item) && item.length <= 500 && item.every(
          child => typeof child === "string" && child.length <= 20_000
        ));
      if (!valid || (typeof item === "string" && item.length > 50_000)) {
        throw new Error("Study sync contains an invalid or oversized value.");
      }
    }
  }
  return value;
}
