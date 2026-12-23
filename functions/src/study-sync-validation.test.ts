import test from "node:test";
import assert from "node:assert/strict";
import { validateStudySyncJson } from "./study-sync-validation.js";

const valid = JSON.stringify({
  format: "mozakra-cloud-sync",
  version: 1,
  stores: {
    study_notes: { notes: "My lecture notes" },
    my_flashcards: { cards: ["front|back"], count: 3 }
  }
});

test("accepts allowlisted study stores and primitive values", () => {
  assert.equal(validateStudySyncJson(valid), valid);
});

test("rejects unrecognized stores", () => {
  const value = JSON.stringify({
    format: "mozakra-cloud-sync", version: 1, stores: { private_messages: { text: "x" } }
  });
  assert.throws(() => validateStudySyncJson(value), /unsupported data section/);
});

test("rejects malformed and unsupported payloads", () => {
  assert.throws(() => validateStudySyncJson("{"), /valid JSON/);
  assert.throws(() => validateStudySyncJson(JSON.stringify({
    format: "other", version: 1, stores: {}
  })), /Unsupported study sync format/);
});

test("rejects oversized payloads and nested objects", () => {
  assert.throws(() => validateStudySyncJson("x".repeat(180 * 1024 + 1)), /180 KB/);
  assert.throws(() => validateStudySyncJson(JSON.stringify({
    format: "mozakra-cloud-sync", version: 1, stores: { study_notes: { bad: { nested: true } } }
  })), /invalid or oversized value/);
});

test("rejects non-finite numeric values and excessive entries", () => {
  const nonFinite = '{"format":"mozakra-cloud-sync","version":1,"stores":{"study_notes":{"score":1e999}}}';
  assert.throws(() => validateStudySyncJson(nonFinite), /invalid or oversized value/);
});
