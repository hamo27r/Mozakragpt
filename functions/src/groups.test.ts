import test from "node:test";
import assert from "node:assert/strict";
import { HttpsError } from "firebase-functions/v2/https";
import { normalizeInviteCode, validateGroupDescription, validateGroupName } from "./group-validation.js";

test("group name is trimmed and control characters are removed", () => {
  assert.equal(validateGroupName("  Anatomy\u0000 Group  "), "Anatomy Group");
});

test("group name length is bounded", () => {
  assert.throws(() => validateGroupName("ab"), HttpsError);
  assert.throws(() => validateGroupName("x".repeat(61)), HttpsError);
});

test("description is optional and bounded", () => {
  assert.equal(validateGroupDescription(undefined), "");
  assert.equal(validateGroupDescription("  Study together  "), "Study together");
  assert.throws(() => validateGroupDescription("x".repeat(301)), HttpsError);
});

test("invite codes accept only twelve hexadecimal characters", () => {
  assert.equal(normalizeInviteCode(" a1b2 c3d4 e5f6 "), "A1B2C3D4E5F6");
  assert.throws(() => normalizeInviteCode("short"), HttpsError);
  assert.throws(() => normalizeInviteCode("12345678901Z"), HttpsError);
});
