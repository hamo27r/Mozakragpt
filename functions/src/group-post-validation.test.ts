import test from "node:test";
import assert from "node:assert/strict";
import { validateGroupPostInput, validateGroupPostReference } from "./group-post-validation.js";

const groupId = "AbCdEf0123456789abcd";

test("accepts bounded plain-text group notes", () => {
  assert.deepEqual(validateGroupPostInput({
    groupId, title: "Cell membrane", body: "Remember the key transport mechanisms.", kind: "note"
  }), {
    groupId, title: "Cell membrane", body: "Remember the key transport mechanisms.", kind: "note"
  });
});

test("accepts owner announcement input shape", () => {
  assert.equal(validateGroupPostInput({
    groupId, title: "Exam review", body: "We will review chapter two.", kind: "announcement"
  }).kind, "announcement");
});

test("rejects links, invalid IDs, and empty content", () => {
  assert.throws(() => validateGroupPostInput({
    groupId, title: "Link", body: "Visit https://example.com", kind: "note"
  }), /External links/);
  assert.throws(() => validateGroupPostInput({
    groupId: "bad", title: "Valid", body: "Text", kind: "note"
  }), /Invalid study group/);
  assert.throws(() => validateGroupPostInput({
    groupId, title: "x", body: "", kind: "note"
  }), /title must contain/);
});

test("rejects oversized post text and unknown post kinds", () => {
  assert.throws(() => validateGroupPostInput({
    groupId, title: "Valid title", body: "x".repeat(2001), kind: "note"
  }), /1 to 2,000/);
  assert.throws(() => validateGroupPostInput({
    groupId, title: "Valid title", body: "Text", kind: "direct-message"
  }), /Invalid post type/);
});

test("validates post references", () => {
  assert.deepEqual(validateGroupPostReference(groupId, "ZyXwVu9876543210abcd"), {
    groupId, postId: "ZyXwVu9876543210abcd"
  });
  assert.throws(() => validateGroupPostReference(groupId, "../bad"), /Invalid group post reference/);
});
