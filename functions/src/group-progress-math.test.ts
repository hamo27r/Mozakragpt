import test from "node:test";
import assert from "node:assert/strict";
import { nextGroupProgress } from "./group-progress-math.js";

test("first activity awards ten points and starts a streak", () => {
  assert.deepEqual(nextGroupProgress(null, "2026-12-23"), {
    points: 10, streak: 1, lastActivityDay: "2026-12-23", awarded: true
  });
});

test("second activity on the same day does not award duplicate points", () => {
  assert.deepEqual(nextGroupProgress({
    points: 10, streak: 1, lastActivityDay: "2026-12-23"
  }, "2026-12-23"), {
    points: 10, streak: 1, lastActivityDay: "2026-12-23", awarded: false
  });
});

test("consecutive UTC days extend the streak", () => {
  assert.equal(nextGroupProgress({
    points: 20, streak: 2, lastActivityDay: "2026-12-22"
  }, "2026-12-23").streak, 3);
});

test("a missed day restarts the streak", () => {
  assert.equal(nextGroupProgress({
    points: 20, streak: 7, lastActivityDay: "2026-12-20"
  }, "2026-12-23").streak, 1);
});

test("invalid dates are rejected", () => {
  assert.throws(() => nextGroupProgress(null, "not-a-date"));
});
