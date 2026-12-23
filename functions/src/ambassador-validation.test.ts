import test from "node:test";
import assert from "node:assert/strict";
import { normalizeAmbassadorCode } from "./ambassador-validation.js";

test("normalizes ambassador invitation codes", () => {
  assert.equal(normalizeAmbassadorCode(" abcd 123456 "), "ABCD123456");
});

test("rejects malformed ambassador invitation codes", () => {
  assert.throws(() => normalizeAmbassadorCode("short"), /10 letters or numbers/);
  assert.throws(() => normalizeAmbassadorCode("ABCDEFGHIJ"), /10 letters or numbers/);
  assert.throws(() => normalizeAmbassadorCode(null), /Invitation code is required/);
});
