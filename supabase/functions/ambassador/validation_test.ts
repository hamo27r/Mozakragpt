import { assertEquals, assertThrows } from "jsr:@std/assert";
import { generateInviteCode, normalizeInviteCode } from "./validation.ts";

Deno.test("generated invitation codes match the database's 12-character format", () => {
  const code = generateInviteCode();
  assertEquals(code.length, 12);
  if (!/^[A-F0-9]{12}$/.test(code)) throw new Error("Generated code is not uppercase hexadecimal.");
});

Deno.test("normalizes whitespace and case in invitation codes", () => {
  assertEquals(normalizeInviteCode(" abcd 1234 ef56 "), "ABCD1234EF56");
});

Deno.test("rejects malformed invitation codes", () => {
  assertThrows(() => normalizeInviteCode("short"));
  assertThrows(() => normalizeInviteCode("ABCDEFGHIJKL"));
  assertThrows(() => normalizeInviteCode(null));
});
