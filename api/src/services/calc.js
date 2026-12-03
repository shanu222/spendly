/**
 * All money maths lives here. Amounts are integers in minor units (paisa / cents),
 * so totals never suffer from floating-point rounding.
 */

export const pct = (part, whole) => (whole > 0 ? Math.round((part / whole) * 1000) / 10 : 0);

export function monthBounds(month /* YYYY-MM */) {
  const [y, m] = month.split("-").map(Number);
  const start = new Date(Date.UTC(y, m - 1, 1));
  const end = new Date(Date.UTC(y, m, 0));
  return { start: start.toISOString().slice(0, 10), end: end.toISOString().slice(0, 10), days: end.getUTCDate() };
}

export function prevMonth(month) {
  const [y, m] = month.split("-").map(Number);
  const d = new Date(Date.UTC(y, m - 2, 1));
  return d.toISOString().slice(0, 7);
}

export const currentMonth = (today = new Date()) => today.toISOString().slice(0, 7);

/**
 * Builds the month summary from raw figures.
 * @param {object} p
 * @param {number} p.income monthly income
 * @param {number} p.spent spent so far this month
 * @param {number} p.lastMonthSpent
 * @param {number} p.daysElapsed days of the month that have passed (incl. today)
 * @param {number} p.daysInMonth
 * @param {number} p.billsDueRest bills still due this month
 * @param {number} p.goalMonthly amount the user wants to put into goals this month
 */
export function monthSummary({ income, spent, lastMonthSpent, daysElapsed, daysInMonth, billsDueRest = 0, goalMonthly = 0 }) {
  const daysLeft = Math.max(0, daysInMonth - daysElapsed);
  const dailyAverage = daysElapsed > 0 ? Math.round(spent / daysElapsed) : 0;
  // Early in the month a few large purchases distort the daily pace, so lean on last month instead.
  const reliable = daysElapsed >= 7;
  const paceForecast = spent + dailyAverage * daysLeft + billsDueRest;
  const forecast = reliable ? paceForecast : lastMonthSpent > 0 ? Math.max(spent + billsDueRest, Math.round((paceForecast + lastMonthSpent) / 2)) : paceForecast;
  const remaining = income - spent;
  const spendable = income - goalMonthly - billsDueRest - spent;
  const safeToday = daysLeft + 1 > 0 ? Math.max(0, Math.floor(spendable / (daysLeft + 1))) : 0;
  return {
    income,
    spent,
    remaining,
    dailyAverage,
    forecast,
    daysLeft,
    safeToday,
    forecastReliable: reliable || lastMonthSpent > 0,
    savingsRate: income > 0 ? pct(income - spent, income) : null,
    forecastSavingsRate: income > 0 ? pct(income - forecast, income) : null,
    changeVsLastMonth: lastMonthSpent > 0 ? pct(spent - lastMonthSpent, lastMonthSpent) : null,
  };
}

/** Amount to save each month to reach a goal by its date (rounded up). */
export function goalMonthly({ target, saved, targetDate }, today = new Date()) {
  const left = Math.max(0, target - saved);
  if (!left || !targetDate) return 0;
  const d = new Date(targetDate);
  const months = Math.max(1, (d.getFullYear() - today.getFullYear()) * 12 + (d.getMonth() - today.getMonth()));
  return Math.ceil(left / months);
}

export function nextDueDate(date, frequency) {
  const d = new Date(`${date}T00:00:00Z`);
  if (frequency === "weekly") d.setUTCDate(d.getUTCDate() + 7);
  else if (frequency === "yearly") d.setUTCFullYear(d.getUTCFullYear() + 1);
  else {
    const day = d.getUTCDate();
    d.setUTCDate(1);
    d.setUTCMonth(d.getUTCMonth() + 1);
    const last = new Date(Date.UTC(d.getUTCFullYear(), d.getUTCMonth() + 1, 0)).getUTCDate();
    d.setUTCDate(Math.min(day, last));
  }
  return d.toISOString().slice(0, 10);
}

/** Rule-based saving tips, used on their own or as facts for the AI to phrase. */
export function ruleTips({ categories, summary, currency }) {
  const tips = [];
  const fmt = (n) => `${currency === "PKR" ? "Rs" : currency} ${Math.round(n / 100).toLocaleString("en-US")}`;
  const byChange = [...categories].filter((c) => c.last > 0 && c.spent > c.last * 1.2 && c.spent - c.last > 50000).sort((a, b) => b.spent - b.last - (a.spent - a.last));
  if (byChange[0]) {
    const c = byChange[0];
    tips.push({ title: `${c.name} is up ${Math.round(pct(c.spent - c.last, c.last))}%`, body: `You've spent ${fmt(c.spent)} on ${c.name.toLowerCase()} this month against ${fmt(c.last)} last month. Bringing it back to last month's level saves about ${fmt(c.spent - c.last)}.`, saving: c.spent - c.last });
  }
  const over = categories.filter((c) => c.budget > 0 && c.spent > c.budget);
  over.slice(0, 1).forEach((c) => tips.push({ title: `Over budget on ${c.name}`, body: `You're ${fmt(c.spent - c.budget)} over your ${fmt(c.budget)} budget. Pause non-essential ${c.name.toLowerCase()} spending for the rest of the month.`, saving: c.spent - c.budget }));
  const eating = categories.find((c) => /eating|food|dining|restaurant/i.test(c.name));
  if (eating && summary.spent > 0 && eating.spent / summary.spent > 0.15) {
    tips.push({ title: "Eating out is a big share", body: `Eating out is ${Math.round(pct(eating.spent, summary.spent))}% of your spending. Cooking at home two more times a week could save around ${fmt(Math.round(eating.spent * 0.25))} a month.`, saving: Math.round(eating.spent * 0.25) });
  }
  const subs = categories.find((c) => /subscription/i.test(c.name));
  if (subs && subs.spent > 0) tips.push({ title: "Review your subscriptions", body: `Subscriptions cost you ${fmt(subs.spent)} this month. Cancel any you haven't used in the last 30 days.`, saving: Math.round(subs.spent * 0.3) });
  if (summary.income > 0 && summary.forecastReliable && summary.forecastSavingsRate !== null && summary.forecastSavingsRate < 10) {
    tips.push({ title: "Aim to save at least 10%", body: `At your current pace you'll save about ${Math.max(0, summary.forecastSavingsRate)}% of your income this month. Set aside ${fmt(Math.round(summary.income * 0.1))} as soon as you're paid.`, saving: Math.round(summary.income * 0.1) });
  }
  if (!tips.length && summary.spent > 0) tips.push({ title: "You're on track", body: "Your spending is steady this month. Move whatever is left at month-end straight into a savings goal.", saving: 0 });
  return tips.slice(0, 4);
}
