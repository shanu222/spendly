import test from "node:test";
import assert from "node:assert/strict";
import { goalMonthly, monthBounds, monthSummary, nextDueDate, pct, prevMonth } from "../src/services/calc.js";

test("percentages", () => {
  assert.equal(pct(25, 100), 25);
  assert.equal(pct(1, 3), 33.3);
  assert.equal(pct(5, 0), 0);
});
test("month bounds and previous month", () => {
  assert.deepEqual(monthBounds("2026-02"), { start: "2026-02-01", end: "2026-02-28", days: 28 });
  assert.equal(prevMonth("2026-01"), "2025-12");
});
test("month summary", () => {
  const s = monthSummary({ income: 10000000, spent: 3000000, lastMonthSpent: 2500000, daysElapsed: 10, daysInMonth: 30, billsDueRest: 500000, goalMonthly: 1000000 });
  assert.equal(s.dailyAverage, 300000);
  assert.equal(s.forecast, 3000000 + 300000 * 20 + 500000);
  assert.equal(s.savingsRate, 70);
  assert.equal(s.changeVsLastMonth, 20);
  assert.equal(s.safeToday, Math.floor((10000000 - 1000000 - 500000 - 3000000) / 21));
});
test("goal monthly amount", () => {
  const now = new Date("2026-01-15");
  assert.equal(goalMonthly({ target: 120000, saved: 0, targetDate: "2027-01-15" }, now), 10000);
  assert.equal(goalMonthly({ target: 100, saved: 100, targetDate: "2027-01-15" }, now), 0);
});
test("next due date keeps month-end days valid", () => {
  assert.equal(nextDueDate("2026-01-31", "monthly"), "2026-02-28");
  assert.equal(nextDueDate("2026-03-10", "weekly"), "2026-03-17");
  assert.equal(nextDueDate("2026-03-10", "yearly"), "2027-03-10");
});
