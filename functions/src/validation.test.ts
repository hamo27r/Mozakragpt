import assert from "node:assert/strict";
import test from "node:test";
import { validateStudyAssistantInput } from "./validation.js";

const sourceText = "This is a sufficiently long lecture passage about cellular physiology and transport.";

test("accepts a valid Arabic tutor request", () => {
  const request = validateStudyAssistantInput({
    task: "tutor", language: "ar", sourceText, question: "اشرح النقل عبر الغشاء"
  });
  assert.equal(request.task, "tutor");
  assert.equal(request.language, "ar");
});

test("rejects missing source text", () => {
  assert.throws(() => validateStudyAssistantInput({
    task: "summary", language: "en", sourceText: ""
  }));
});

test("rejects tutor mode without a question", () => {
  assert.throws(() => validateStudyAssistantInput({
    task: "tutor", language: "en", sourceText
  }));
});

test("rejects unsupported tasks and oversized input", () => {
  assert.throws(() => validateStudyAssistantInput({
    task: "translate", language: "en", sourceText
  }));
  assert.throws(() => validateStudyAssistantInput({
    task: "summary", language: "en", sourceText: "x".repeat(30_001)
  }));
});
