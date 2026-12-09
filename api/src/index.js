import express from "express";
import cors from "cors";
import multer from "multer";
import { migrate, pool, query, seedCategories } from "./db.js";
import { adminConfigured, checkAdmin, limit, requireAdmin, requireUser, signAdmin, signFile, signUser, verifyFile } from "./auth.js";
import { addKey, aiSummary, askSpendly, isAiEnabled, listKeys, readReceipt, removeKey, testKey, updateKey, writeInsights } from "./services/ai.js";
import { firebaseEnabled, getAdminAuth, verifyIdToken } from "./services/firebase.js";
import { getSettings, saveSettings } from "./services/settings.js";
import { mailLog, mailReady, mailSender, noteMailError, sendPasswordReset, sendTest, sendVerification } from "./services/mailer.js";
import { deleteUserFiles, r2Enabled, readFile, saveFile } from "./services/storage.js";
import { currentMonth, goalMonthly, monthBounds, monthSummary, nextDueDate, pct, prevMonth, ruleTips } from "./services/calc.js";

if (!process.env.JWT_SECRET || process.env.JWT_SECRET.length < 32) {
  console.error("JWT_SECRET must be at least 32 characters.");
  process.exit(1);
}

const app = express();
app.set("trust proxy", 1);
app.disable("x-powered-by");
const ORIGINS = (process.env.ALLOWED_ORIGINS || "").split(",").map((s) => s.trim()).filter(Boolean);
app.use(
  cors({
    origin(origin, cb) {
      if (!origin || ORIGINS.includes(origin) || /^http:\/\/localhost:\d+$/.test(origin) || /^capacitor:\/\/|^https:\/\/localhost$/.test(origin)) return cb(null, true);
      return cb(null, false);
    },
  })
);
app.use(express.json({ limit: "1mb" }));

const wrap = (fn) => (req, res, next) => Promise.resolve(fn(req, res, next)).catch(next);
const bad = (res, msg, code = 400) => res.status(code).json({ error: msg });
const toMinor = (v) => {
  const n = Number(String(v ?? "").replace(/,/g, ""));
  return Number.isFinite(n) ? Math.round(n * 100) : NaN;
};
const isDate = (s) => /^\d{4}-\d{2}-\d{2}$/.test(String(s || ""));
const today = () => new Date().toISOString().slice(0, 10);
const API_BASE = (process.env.PUBLIC_API_URL || "").replace(/\/$/, "");
const fileUrl = (req, userId, fileId) => (fileId ? `${API_BASE || `${req.protocol}://${req.get("host")}`}/files/${fileId}?t=${signFile(userId, fileId)}` : null);
const merchantKey = (m) => String(m || "").toLowerCase().replace(/[^a-z0-9]+/g, " ").trim().slice(0, 60);
const fmtMoney = (minor, cur) => `${cur === "PKR" ? "Rs" : cur} ${(minor / 100).toLocaleString("en-US", { maximumFractionDigits: 0 })}`;

async function getUser(id) {
  const { rows } = await query("SELECT id, name, email, currency, monthly_income, onboarded, created_at, auth_provider FROM users WHERE id = $1", [id]);
  return rows[0] || null;
}
const publicUser = (u) => u && { id: u.id, name: u.name, email: u.email, currency: u.currency, monthlyIncome: Number(u.monthly_income), onboarded: u.onboarded, createdAt: u.created_at, provider: u.auth_provider || "password" };
const expenseOut = (req, e) => ({
  id: e.id, amount: Number(e.amount), date: e.date instanceof Date ? e.date.toISOString().slice(0, 10) : e.date, merchant: e.merchant, note: e.note,
  categoryId: e.category_id, paymentMethod: e.payment_method, source: e.source, items: e.items || [], receiptUrl: fileUrl(req, e.user_id, e.file_id), billId: e.bill_id,
});

// ---------------- health ----------------
app.get("/", (req, res) => res.json({ service: "Spendly API", ok: true }));
app.get("/health", wrap(async (req, res) => {
  await query("SELECT 1");
  res.json({ status: "ok", ai: await isAiEnabled(), signIn: firebaseEnabled, email: await mailReady(), storage: r2Enabled ? "r2" : "database" });
}));

// ---------------- auth ----------------
// Sign-in is handled by Firebase (email with verification link, or Google). The app sends the Firebase
// ID token here once; we check it and return our own session token.
app.post("/auth/firebase", limit("auth", 30, 15 * 60 * 1000), wrap(async (req, res) => {
  if (!firebaseEnabled) return bad(res, "Sign-in is temporarily unavailable. Please try again later.", 503);
  let fb;
  try {
    fb = await verifyIdToken(req.body?.idToken);
  } catch (e) {
    console.warn("[auth] token rejected:", e.code || e.message);
    return bad(res, "We couldn't confirm your sign-in. Please try again.", 401);
  }
  if (!fb.emailVerified) return res.status(403).json({ error: "Please confirm your email address first.", code: "verify_email" });
  const name = String(req.body?.name || fb.name || fb.email.split("@")[0]).trim().slice(0, 80);
  // One account per email: whichever method created it (email or Google) is the only way in.
  let { rows } = await query("SELECT * FROM users WHERE email = $1", [fb.email]);
  if (rows.length) {
    const method = rows[0].auth_provider || "password";
    const wanted = fb.provider === "google.com" ? "google.com" : "password";
    if (rows[0].firebase_uid && method !== wanted) {
      return res.status(409).json({
        code: method === "google.com" ? "use_google" : "use_email",
        error: method === "google.com"
          ? "This email is registered with Google. Please use Continue with Google."
          : "This email is registered with email and password. Please sign in with your email and password.",
      });
    }
    if (rows[0].firebase_uid && rows[0].firebase_uid !== fb.uid) {
      return res.status(409).json({ code: "use_email", error: "This email is already registered. Please sign in with the method you used before." });
    }
    if (!rows[0].firebase_uid) ({ rows } = await query("UPDATE users SET firebase_uid = $1, auth_provider = $2 WHERE id = $3 RETURNING *", [fb.uid, wanted, rows[0].id]));
  }
  let created = false;
  if (!rows.length) {
    const client = await pool.connect();
    try {
      await client.query("BEGIN");
      ({ rows } = await client.query("INSERT INTO users (name, email, firebase_uid, auth_provider) VALUES ($1,$2,$3,$4) RETURNING *", [name, fb.email, fb.uid, fb.provider === "google.com" ? "google.com" : "password"]));
      await seedCategories(rows[0].id, client);
      await client.query("COMMIT");
      created = true;
    } catch (e) {
      await client.query("ROLLBACK");
      if (e.code === "23505") return bad(res, "An account with this email already exists. Please sign in.", 409);
      throw e;
    } finally {
      client.release();
    }
  }
  if (rows[0].disabled) return bad(res, "This account has been suspended. Please contact support.", 403);
  res.status(created ? 201 : 200).json({ token: signUser(rows[0]), user: publicUser(rows[0]) });
}));

async function removeFirebaseUser(uid) {
  if (!uid) return;
  const a = await getAdminAuth();
  if (a) await a.deleteUser(uid).catch((e) => console.warn("[firebase-admin] delete user:", e.message));
}

// Which sign-in method an email uses, so the app can point people to the right button.
app.post("/auth/method", limit("auth-method", 20, 10 * 60 * 1000), wrap(async (req, res) => {
  const email = String(req.body?.email || "").trim().toLowerCase();
  if (!email) return res.json({ method: null });
  const { rows } = await query("SELECT auth_provider, firebase_uid FROM users WHERE email = $1", [email]);
  res.json({ method: rows[0]?.firebase_uid ? rows[0].auth_provider || "password" : null });
}));

// Branded account emails sent through Resend. 503 tells the app to use Firebase's own emails instead.
app.post("/auth/send-verification", limit("auth-mail", 6, 15 * 60 * 1000), wrap(async (req, res) => {
  if (!(await mailReady())) return res.status(503).json({ code: "fallback", error: "Unavailable" });
  let fb;
  try { fb = await verifyIdToken(req.body?.idToken); } catch { return bad(res, "Please sign in again.", 401); }
  if (fb.emailVerified) return res.json({ ok: true, verified: true });
  try {
    await sendVerification(fb.email, String(req.body?.name || fb.name || ""));
  } catch (e) {
    console.error("[mail] verification failed:", e.message);
    noteMailError("Confirmation email", e);
    return res.status(503).json({ code: "fallback", error: "Unavailable" });
  }
  res.json({ ok: true });
}));

app.post("/auth/send-reset", limit("auth-mail", 6, 15 * 60 * 1000), wrap(async (req, res) => {
  const email = String(req.body?.email || "").trim().toLowerCase();
  if (!email) return bad(res, "Enter your email.");
  const { rows } = await query("SELECT auth_provider FROM users WHERE email = $1", [email]);
  if (rows[0]?.auth_provider === "google.com") return res.json({ ok: true, method: "google.com" });
  if (!(await mailReady())) return res.status(503).json({ code: "fallback", error: "Unavailable" });
  try {
    await sendPasswordReset(email);
  } catch (e) {
    if (e.code === "auth/user-not-found" || e.errorInfo?.code === "auth/user-not-found") return res.json({ ok: true });
    console.error("[mail] reset failed:", e.message);
    noteMailError("Password reset email", e);
    return res.status(503).json({ code: "fallback", error: "Unavailable" });
  }
  res.json({ ok: true });
}));

app.get("/me", requireUser, wrap(async (req, res) => {
  const u = await getUser(req.userId);
  if (!u) return bad(res, "Account not found.", 401);
  res.json({ user: publicUser(u), features: { ai: await isAiEnabled(), ads: (await getSettings()).ads_off !== "1" } });
}));

app.patch("/me", requireUser, wrap(async (req, res) => {
  const b = req.body || {};
  const sets = [];
  const vals = [];
  if (b.name !== undefined) { vals.push(String(b.name).trim().slice(0, 80) || "You"); sets.push(`name = $${vals.length}`); }
  if (b.currency !== undefined) { vals.push(String(b.currency).toUpperCase().slice(0, 3)); sets.push(`currency = $${vals.length}`); }
  if (b.monthlyIncome !== undefined) { const v = toMinor(b.monthlyIncome); if (!(v >= 0)) return bad(res, "Income must be a positive number."); vals.push(v); sets.push(`monthly_income = $${vals.length}`); }
  if (b.onboarded !== undefined) { vals.push(Boolean(b.onboarded)); sets.push(`onboarded = $${vals.length}`); }
  if (sets.length) { vals.push(req.userId); await query(`UPDATE users SET ${sets.join(", ")} WHERE id = $${vals.length}`, vals); }
  res.json({ user: publicUser(await getUser(req.userId)) });
}));

app.delete("/me", requireUser, wrap(async (req, res) => {
  await deleteUserFiles(req.userId);
  const { rows } = await query("DELETE FROM users WHERE id = $1 RETURNING firebase_uid", [req.userId]);
  await removeFirebaseUser(rows[0]?.firebase_uid);
  res.json({ ok: true });
}));

// ---------------- categories ----------------
app.get("/categories", requireUser, wrap(async (req, res) => {
  const { rows } = await query("SELECT id, name, icon, color, archived FROM categories WHERE user_id = $1 ORDER BY sort, id", [req.userId]);
  res.json({ categories: rows });
}));
app.post("/categories", requireUser, wrap(async (req, res) => {
  const name = String(req.body?.name || "").trim().slice(0, 40);
  if (!name) return bad(res, "Give the category a name.");
  const { rows } = await query("INSERT INTO categories (user_id, name, icon, color, sort) VALUES ($1,$2,$3,$4, 100) RETURNING id, name, icon, color, archived", [req.userId, name, String(req.body?.icon || "circle"), String(req.body?.color || "#94A3B8")]);
  res.status(201).json({ category: rows[0] });
}));
app.patch("/categories/:id", requireUser, wrap(async (req, res) => {
  const b = req.body || {};
  const { rows } = await query(
    `UPDATE categories SET name = COALESCE($3, name), icon = COALESCE($4, icon), color = COALESCE($5, color), archived = COALESCE($6, archived)
     WHERE id = $1 AND user_id = $2 RETURNING id, name, icon, color, archived`,
    [req.params.id, req.userId, b.name ? String(b.name).slice(0, 40) : null, b.icon || null, b.color || null, typeof b.archived === "boolean" ? b.archived : null]
  );
  if (!rows.length) return bad(res, "Category not found.", 404);
  res.json({ category: rows[0] });
}));

// ---------------- expenses ----------------
app.get("/expenses", requireUser, wrap(async (req, res) => {
  const where = ["e.user_id = $1"];
  const vals = [req.userId];
  if (req.query.month && /^\d{4}-\d{2}$/.test(req.query.month)) {
    const b = monthBounds(req.query.month);
    vals.push(b.start, b.end);
    where.push(`e.date BETWEEN $${vals.length - 1} AND $${vals.length}`);
  }
  if (req.query.category) { vals.push(Number(req.query.category)); where.push(`e.category_id = $${vals.length}`); }
  if (req.query.q) { vals.push(`%${String(req.query.q).slice(0, 60)}%`); where.push(`(e.merchant ILIKE $${vals.length} OR e.note ILIKE $${vals.length})`); }
  const lim = Math.min(500, Number(req.query.limit) || 200);
  const { rows } = await query(`SELECT e.* FROM expenses e WHERE ${where.join(" AND ")} ORDER BY e.date DESC, e.id DESC LIMIT ${lim}`, vals);
  res.json({ expenses: rows.map((e) => expenseOut(req, e)) });
}));

async function validExpense(req, b) {
  const amount = toMinor(b.amount);
  if (!(amount > 0)) return "Enter an amount greater than zero.";
  if (amount > 1e13) return "That amount looks too large.";
  if (!isDate(b.date)) return "Choose a date.";
  if (b.categoryId) {
    const c = await query("SELECT 1 FROM categories WHERE id = $1 AND user_id = $2", [b.categoryId, req.userId]);
    if (!c.rowCount) return "Choose a valid category.";
  }
  return null;
}
const cleanItems = (items) =>
  (Array.isArray(items) ? items : []).slice(0, 60).map((i) => ({ name: String(i.name || "").slice(0, 80), qty: Number(i.qty) || 1, amount: Math.round(Number(i.amount) * 100) || 0 })).filter((i) => i.name);

app.post("/expenses", requireUser, wrap(async (req, res) => {
  const b = req.body || {};
  const err = await validExpense(req, b);
  if (err) return bad(res, err);
  let fileId = null;
  if (b.fileId) {
    const f = await query("SELECT id FROM files WHERE id = $1 AND user_id = $2", [b.fileId, req.userId]);
    fileId = f.rows[0]?.id || null;
  }
  const { rows } = await query(
    `INSERT INTO expenses (user_id, amount, date, merchant, note, category_id, payment_method, source, file_id, items)
     VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) RETURNING *`,
    [req.userId, toMinor(b.amount), b.date, String(b.merchant || "").trim().slice(0, 80) || null, String(b.note || "").trim().slice(0, 300) || null, b.categoryId || null,
      ["cash", "card", "bank_transfer", "wallet"].includes(b.paymentMethod) ? b.paymentMethod : "cash", fileId ? "receipt" : "manual", fileId, JSON.stringify(cleanItems(b.items))]
  );
  // Learn the merchant's category for next time.
  if (b.merchant && b.categoryId) {
    await query("INSERT INTO merchant_rules (user_id, merchant_key, category_id) VALUES ($1,$2,$3) ON CONFLICT (user_id, merchant_key) DO UPDATE SET category_id = EXCLUDED.category_id", [req.userId, merchantKey(b.merchant), b.categoryId]);
  }
  res.status(201).json({ expense: expenseOut(req, rows[0]) });
}));

app.patch("/expenses/:id", requireUser, wrap(async (req, res) => {
  const b = req.body || {};
  const err = await validExpense(req, b);
  if (err) return bad(res, err);
  const { rows } = await query(
    `UPDATE expenses SET amount=$3, date=$4, merchant=$5, note=$6, category_id=$7, payment_method=$8 WHERE id=$1 AND user_id=$2 RETURNING *`,
    [req.params.id, req.userId, toMinor(b.amount), b.date, String(b.merchant || "").trim().slice(0, 80) || null, String(b.note || "").trim().slice(0, 300) || null, b.categoryId || null,
      ["cash", "card", "bank_transfer", "wallet"].includes(b.paymentMethod) ? b.paymentMethod : "cash"]
  );
  if (!rows.length) return bad(res, "Expense not found.", 404);
  if (b.merchant && b.categoryId) await query("INSERT INTO merchant_rules (user_id, merchant_key, category_id) VALUES ($1,$2,$3) ON CONFLICT (user_id, merchant_key) DO UPDATE SET category_id = EXCLUDED.category_id", [req.userId, merchantKey(b.merchant), b.categoryId]);
  res.json({ expense: expenseOut(req, rows[0]) });
}));

app.delete("/expenses/:id", requireUser, wrap(async (req, res) => {
  await query("DELETE FROM expenses WHERE id = $1 AND user_id = $2", [req.params.id, req.userId]);
  res.json({ ok: true });
}));

app.get("/expenses/export.csv", requireUser, wrap(async (req, res) => {
  const u = await getUser(req.userId);
  const { rows } = await query(
    `SELECT e.date, e.merchant, c.name AS category, e.amount, e.payment_method, e.note FROM expenses e LEFT JOIN categories c ON c.id = e.category_id WHERE e.user_id = $1 ORDER BY e.date DESC, e.id DESC`,
    [req.userId]
  );
  const esc = (v) => `"${String(v ?? "").replace(/"/g, '""')}"`;
  const lines = [["Date", "Merchant", "Category", `Amount (${u.currency})`, "Payment method", "Note"].map(esc).join(",")];
  rows.forEach((r) => lines.push([r.date, r.merchant, r.category, (Number(r.amount) / 100).toFixed(2), r.payment_method, r.note].map(esc).join(",")));
  res.setHeader("Content-Type", "text/csv; charset=utf-8");
  res.setHeader("Content-Disposition", `attachment; filename="spendly-expenses-${today()}.csv"`);
  res.send(`﻿${lines.join("\n")}`);
}));

// ---------------- receipts ----------------
const upload = multer({ storage: multer.memoryStorage(), limits: { fileSize: 8 * 1024 * 1024, files: 1 } });
const RECEIPT_TYPES = ["image/jpeg", "image/png", "image/webp"];

app.post("/receipts", requireUser, limit("receipt", 40, 60 * 60 * 1000), upload.single("file"), wrap(async (req, res) => {
  if (!req.file) return bad(res, "No image received.");
  if (!RECEIPT_TYPES.includes(req.file.mimetype)) return bad(res, "Upload a JPG, PNG or WebP image.");
  const fileId = await saveFile(req.userId, req.file.buffer, req.file.mimetype);
  const u = await getUser(req.userId);
  const cats = (await query("SELECT id, name FROM categories WHERE user_id = $1 AND NOT archived ORDER BY sort, id", [req.userId])).rows;
  if (!(await isAiEnabled())) return res.json({ fileId, receiptUrl: fileUrl(req, req.userId, fileId), draft: null, message: "We couldn't read this one automatically. Please fill in the details." });
  let ai = null;
  try {
    ai = await readReceipt({ userId: req.userId, image: { mime: req.file.mimetype, base64: req.file.buffer.toString("base64") }, categories: cats.map((c) => c.name), currency: u.currency, today: today() });
  } catch (e) {
    console.error("[receipt]", e.message);
  }
  if (!ai || ai.total == null) {
    return res.json({ fileId, receiptUrl: fileUrl(req, req.userId, fileId), draft: null, message: ai?.notes || "We couldn't read this receipt clearly. Please check the details and fill them in." });
  }
  // Prefer the user's own rule for this merchant over the AI's guess.
  let categoryId = cats.find((c) => c.name.toLowerCase() === String(ai.category || "").toLowerCase())?.id || null;
  let learned = false;
  if (ai.merchant) {
    const rule = await query("SELECT category_id FROM merchant_rules WHERE user_id = $1 AND merchant_key = $2", [req.userId, merchantKey(ai.merchant)]);
    if (rule.rowCount) { categoryId = rule.rows[0].category_id; learned = true; }
  }
  const items = (ai.items || []).filter((i) => i && i.name);
  const itemsSum = items.reduce((s, i) => s + (Number(i.amount) || 0), 0);
  const expected = itemsSum + (Number(ai.tax) || 0) - (Number(ai.discount) || 0);
  const warnings = [];
  if (items.length && ai.total && Math.abs(expected - ai.total) / ai.total > 0.02) warnings.push("The items don't add up exactly to the total. Please check the total.");
  let date = isDate(ai.date) ? ai.date : today();
  if (date > today()) { warnings.push("The date on the receipt is in the future, so we've used today's date."); date = today(); }
  if (ai.currency && ai.currency.toUpperCase() !== u.currency) warnings.push(`This receipt is in ${ai.currency.toUpperCase()}; amounts are saved in ${u.currency}.`);
  const dup = await query("SELECT id FROM expenses WHERE user_id = $1 AND amount = $2 AND date BETWEEN ($3::date - 3) AND ($3::date + 3) AND lower(coalesce(merchant,'')) = lower($4) LIMIT 1", [req.userId, Math.round(ai.total * 100), date, ai.merchant || ""]);
  if (dup.rowCount) warnings.push("You may have added this receipt already.");
  res.json({
    fileId,
    receiptUrl: fileUrl(req, req.userId, fileId),
    draft: {
      amount: ai.total, date, merchant: ai.merchant || "", categoryId, paymentMethod: ["cash", "card", "bank_transfer", "wallet"].includes(ai.payment_method) ? ai.payment_method : "cash",
      items: items.map((i) => ({ name: i.name, qty: i.qty || 1, amount: i.amount })), tax: ai.tax, discount: ai.discount,
      confidence: { ...ai.confidence, category: learned ? 1 : ai.confidence?.category },
    },
    warnings,
  });
}));

app.get("/files/:id", wrap(async (req, res) => {
  let p;
  try { p = verifyFile(String(req.query.t || "")); } catch { return res.status(403).end(); }
  if (p.f !== req.params.id) return res.status(403).end();
  const f = await readFile(p.sub, req.params.id);
  if (!f) return res.status(404).end();
  res.setHeader("Cache-Control", "private, max-age=3600");
  if (f.redirect) return res.redirect(302, f.redirect);
  res.setHeader("Content-Type", f.mime);
  return res.end(f.data);
}));

// ---------------- budgets ----------------
app.put("/budgets/:categoryId", requireUser, wrap(async (req, res) => {
  const amount = toMinor(req.body?.amount);
  const c = await query("SELECT 1 FROM categories WHERE id = $1 AND user_id = $2", [req.params.categoryId, req.userId]);
  if (!c.rowCount) return bad(res, "Category not found.", 404);
  if (!(amount > 0)) { await query("DELETE FROM budgets WHERE user_id = $1 AND category_id = $2", [req.userId, req.params.categoryId]); return res.json({ ok: true }); }
  await query("INSERT INTO budgets (user_id, category_id, amount) VALUES ($1,$2,$3) ON CONFLICT (user_id, category_id) DO UPDATE SET amount = EXCLUDED.amount", [req.userId, req.params.categoryId, amount]);
  res.json({ ok: true });
}));

// ---------------- goals ----------------
const goalOut = (g) => ({ id: g.id, name: g.name, target: Number(g.target), saved: Number(g.saved), targetDate: g.target_date ? new Date(g.target_date).toISOString().slice(0, 10) : null, emoji: g.emoji, monthly: goalMonthly({ target: Number(g.target), saved: Number(g.saved), targetDate: g.target_date }) });
app.get("/goals", requireUser, wrap(async (req, res) => {
  const { rows } = await query("SELECT * FROM goals WHERE user_id = $1 ORDER BY created_at", [req.userId]);
  res.json({ goals: rows.map(goalOut) });
}));
app.post("/goals", requireUser, wrap(async (req, res) => {
  const b = req.body || {};
  const target = toMinor(b.target);
  if (!String(b.name || "").trim()) return bad(res, "Name your goal.");
  if (!(target > 0)) return bad(res, "Set a target amount.");
  const { rows } = await query("INSERT INTO goals (user_id, name, target, saved, target_date, emoji) VALUES ($1,$2,$3,$4,$5,$6) RETURNING *", [req.userId, String(b.name).trim().slice(0, 60), target, Math.max(0, toMinor(b.saved) || 0), isDate(b.targetDate) ? b.targetDate : null, String(b.emoji || "🎯").slice(0, 4)]);
  res.status(201).json({ goal: goalOut(rows[0]) });
}));
app.patch("/goals/:id", requireUser, wrap(async (req, res) => {
  const b = req.body || {};
  const { rows } = await query(
    "UPDATE goals SET name = COALESCE($3, name), target = COALESCE($4, target), target_date = $5, emoji = COALESCE($6, emoji) WHERE id = $1 AND user_id = $2 RETURNING *",
    [req.params.id, req.userId, b.name ? String(b.name).slice(0, 60) : null, toMinor(b.target) > 0 ? toMinor(b.target) : null, isDate(b.targetDate) ? b.targetDate : null, b.emoji || null]
  );
  if (!rows.length) return bad(res, "Goal not found.", 404);
  res.json({ goal: goalOut(rows[0]) });
}));
app.post("/goals/:id/add", requireUser, wrap(async (req, res) => {
  const amount = toMinor(req.body?.amount);
  if (!amount) return bad(res, "Enter an amount.");
  const { rows } = await query("UPDATE goals SET saved = GREATEST(0, saved + $3) WHERE id = $1 AND user_id = $2 RETURNING *", [req.params.id, req.userId, amount]);
  if (!rows.length) return bad(res, "Goal not found.", 404);
  res.json({ goal: goalOut(rows[0]) });
}));
app.delete("/goals/:id", requireUser, wrap(async (req, res) => {
  await query("DELETE FROM goals WHERE id = $1 AND user_id = $2", [req.params.id, req.userId]);
  res.json({ ok: true });
}));

// ---------------- bills & subscriptions ----------------
const billOut = (b) => ({ id: b.id, name: b.name, amount: Number(b.amount), categoryId: b.category_id, frequency: b.frequency, nextDue: new Date(b.next_due).toISOString().slice(0, 10), active: b.active });
app.get("/bills", requireUser, wrap(async (req, res) => {
  const { rows } = await query("SELECT * FROM bills WHERE user_id = $1 ORDER BY next_due", [req.userId]);
  res.json({ bills: rows.map(billOut) });
}));
app.post("/bills", requireUser, wrap(async (req, res) => {
  const b = req.body || {};
  if (!String(b.name || "").trim()) return bad(res, "Name the bill.");
  if (!(toMinor(b.amount) > 0)) return bad(res, "Enter the amount.");
  if (!isDate(b.nextDue)) return bad(res, "Choose the next due date.");
  const { rows } = await query("INSERT INTO bills (user_id, name, amount, category_id, frequency, next_due) VALUES ($1,$2,$3,$4,$5,$6) RETURNING *", [req.userId, String(b.name).trim().slice(0, 60), toMinor(b.amount), b.categoryId || null, ["weekly", "monthly", "yearly"].includes(b.frequency) ? b.frequency : "monthly", b.nextDue]);
  res.status(201).json({ bill: billOut(rows[0]) });
}));
app.patch("/bills/:id", requireUser, wrap(async (req, res) => {
  const b = req.body || {};
  const { rows } = await query(
    "UPDATE bills SET name = COALESCE($3, name), amount = COALESCE($4, amount), category_id = $5, frequency = COALESCE($6, frequency), next_due = COALESCE($7, next_due), active = COALESCE($8, active) WHERE id = $1 AND user_id = $2 RETURNING *",
    [req.params.id, req.userId, b.name || null, toMinor(b.amount) > 0 ? toMinor(b.amount) : null, b.categoryId || null, b.frequency || null, isDate(b.nextDue) ? b.nextDue : null, typeof b.active === "boolean" ? b.active : null]
  );
  if (!rows.length) return bad(res, "Bill not found.", 404);
  res.json({ bill: billOut(rows[0]) });
}));
app.post("/bills/:id/pay", requireUser, wrap(async (req, res) => {
  const { rows } = await query("SELECT * FROM bills WHERE id = $1 AND user_id = $2", [req.params.id, req.userId]);
  if (!rows.length) return bad(res, "Bill not found.", 404);
  const bill = rows[0];
  const due = new Date(bill.next_due).toISOString().slice(0, 10);
  await query("INSERT INTO expenses (user_id, amount, date, merchant, category_id, payment_method, source, bill_id) VALUES ($1,$2,$3,$4,$5,'bank_transfer','bill',$6)", [req.userId, bill.amount, today(), bill.name, bill.category_id, bill.id]);
  const updated = await query("UPDATE bills SET next_due = $3 WHERE id = $1 AND user_id = $2 RETURNING *", [bill.id, req.userId, nextDueDate(due, bill.frequency)]);
  res.json({ bill: billOut(updated.rows[0]) });
}));
app.delete("/bills/:id", requireUser, wrap(async (req, res) => {
  await query("DELETE FROM bills WHERE id = $1 AND user_id = $2", [req.params.id, req.userId]);
  res.json({ ok: true });
}));

// ---------------- overview & insights ----------------
async function buildOverview(userId, month) {
  const u = await getUser(userId);
  const { start, end, days } = monthBounds(month);
  const prev = monthBounds(prevMonth(month));
  const isCurrent = month === currentMonth();
  const daysElapsed = isCurrent ? new Date().getUTCDate() : days;

  const [cats, spentRows, lastRows, daily, trend, bills, goals, budgets] = await Promise.all([
    query("SELECT id, name, icon, color FROM categories WHERE user_id = $1 AND NOT archived ORDER BY sort, id", [userId]),
    query("SELECT category_id, SUM(amount)::bigint AS total, COUNT(*)::int AS n FROM expenses WHERE user_id = $1 AND date BETWEEN $2 AND $3 GROUP BY category_id", [userId, start, end]),
    query("SELECT category_id, SUM(amount)::bigint AS total FROM expenses WHERE user_id = $1 AND date BETWEEN $2 AND $3 GROUP BY category_id", [userId, prev.start, prev.end]),
    query("SELECT date, SUM(amount)::bigint AS total FROM expenses WHERE user_id = $1 AND date BETWEEN $2 AND $3 GROUP BY date ORDER BY date", [userId, start, end]),
    query("SELECT to_char(date, 'YYYY-MM') AS m, SUM(amount)::bigint AS total FROM expenses WHERE user_id = $1 AND date >= ($2::date - INTERVAL '5 months') AND date <= $3 GROUP BY m ORDER BY m", [userId, start, end]),
    query("SELECT * FROM bills WHERE user_id = $1 AND active ORDER BY next_due", [userId]),
    query("SELECT * FROM goals WHERE user_id = $1", [userId]),
    query("SELECT category_id, amount FROM budgets WHERE user_id = $1", [userId]),
  ]);
  const spentBy = Object.fromEntries(spentRows.rows.map((r) => [r.category_id, Number(r.total)]));
  const countBy = Object.fromEntries(spentRows.rows.map((r) => [r.category_id, r.n]));
  const lastBy = Object.fromEntries(lastRows.rows.map((r) => [r.category_id, Number(r.total)]));
  const budgetBy = Object.fromEntries(budgets.rows.map((r) => [r.category_id, Number(r.amount)]));
  const spent = spentRows.rows.reduce((s, r) => s + Number(r.total), 0);
  const lastSpent = lastRows.rows.reduce((s, r) => s + Number(r.total), 0);
  const billsDueRest = isCurrent ? bills.rows.filter((b) => { const d = new Date(b.next_due).toISOString().slice(0, 10); return d >= new Date().toISOString().slice(0, 10) && d <= end; }).reduce((s, b) => s + Number(b.amount), 0) : 0;
  const goalPlan = goals.rows.reduce((s, g) => s + goalMonthly({ target: Number(g.target), saved: Number(g.saved), targetDate: g.target_date }), 0);
  const income = Number(u.monthly_income);
  const summary = monthSummary({ income, spent, lastMonthSpent: lastSpent, daysElapsed, daysInMonth: days, billsDueRest, goalMonthly: goalPlan });

  const categories = cats.rows
    .map((c) => ({ id: c.id, name: c.name, icon: c.icon, color: c.color, spent: spentBy[c.id] || 0, count: countBy[c.id] || 0, last: lastBy[c.id] || 0, budget: budgetBy[c.id] || 0, share: pct(spentBy[c.id] || 0, spent) }))
    .sort((a, b) => b.spent - a.spent);
  const uncategorised = spentBy.null || spentBy.undefined || 0;
  if (uncategorised) categories.push({ id: null, name: "Uncategorised", icon: "circle-help", color: "#CBD5E1", spent: uncategorised, count: countBy.null || 0, last: lastBy.null || 0, budget: 0, share: pct(uncategorised, spent) });

  const months = [];
  for (let i = 5; i >= 0; i -= 1) {
    const [y, m] = month.split("-").map(Number);
    months.push(new Date(Date.UTC(y, m - 1 - i, 1)).toISOString().slice(0, 7));
  }
  const trendBy = Object.fromEntries(trend.rows.map((r) => [r.m, Number(r.total)]));
  const dailyBy = Object.fromEntries(daily.rows.map((r) => [new Date(r.date).toISOString().slice(0, 10), Number(r.total)]));
  const dailySeries = [];
  let running = 0;
  for (let d = 1; d <= days; d += 1) {
    const key = `${month}-${String(d).padStart(2, "0")}`;
    running += dailyBy[key] || 0;
    dailySeries.push({ day: d, amount: dailyBy[key] || 0, cumulative: d <= daysElapsed ? running : null });
  }
  const budgetTotal = Object.values(budgetBy).reduce((s, v) => s + v, 0);
  return {
    user: u, month, summary: { ...summary, budgetTotal, budgetUsed: pct(spent, budgetTotal), billsDueRest, goalMonthly: goalPlan, lastMonthSpent: lastSpent },
    categories, trend: months.map((m) => ({ month: m, total: trendBy[m] || 0 })), daily: dailySeries,
    bills: bills.rows.map(billOut).slice(0, 6), goals: goals.rows.map(goalOut),
  };
}

app.get("/overview", requireUser, wrap(async (req, res) => {
  const month = /^\d{4}-\d{2}$/.test(String(req.query.month || "")) ? req.query.month : currentMonth();
  const o = await buildOverview(req.userId, month);
  const recent = await query("SELECT * FROM expenses WHERE user_id = $1 ORDER BY date DESC, id DESC LIMIT 6", [req.userId]);
  const { user, ...rest } = o;
  res.json({ ...rest, currency: user.currency, recent: recent.rows.map((e) => expenseOut(req, e)) });
}));

const insightCache = new Map();
app.get("/insights", requireUser, wrap(async (req, res) => {
  const month = /^\d{4}-\d{2}$/.test(String(req.query.month || "")) ? req.query.month : currentMonth();
  const o = await buildOverview(req.userId, month);
  const cur = o.user.currency;
  const tips = ruleTips({ categories: o.categories, summary: o.summary, currency: cur });
  const { start, end } = monthBounds(month);
  const big = await query("SELECT merchant, amount, date FROM expenses WHERE user_id = $1 AND date BETWEEN $2 AND $3 ORDER BY amount DESC LIMIT 3", [req.userId, start, end]);
  const merchants = await query("SELECT merchant, SUM(amount)::bigint AS total, COUNT(*)::int AS n FROM expenses WHERE user_id = $1 AND date BETWEEN $2 AND $3 AND merchant IS NOT NULL GROUP BY merchant ORDER BY total DESC LIMIT 5", [req.userId, start, end]);
  const facts = {
    month, currency: cur,
    income: fmtMoney(o.summary.income, cur), spent: fmtMoney(o.summary.spent, cur), lastMonthSpent: fmtMoney(o.summary.lastMonthSpent, cur),
    changeVsLastMonthPercent: o.summary.changeVsLastMonth, savingsRatePercent: o.summary.savingsRate, forecastMonthEnd: fmtMoney(o.summary.forecast, cur), dailyAverage: fmtMoney(o.summary.dailyAverage, cur),
    categories: o.categories.filter((c) => c.spent || c.last).slice(0, 8).map((c) => ({ name: c.name, spent: fmtMoney(c.spent, cur), lastMonth: fmtMoney(c.last, cur), sharePercent: c.share, budget: c.budget ? fmtMoney(c.budget, cur) : null })),
    biggestExpenses: big.rows.map((r) => ({ merchant: r.merchant, amount: fmtMoney(Number(r.amount), cur) })),
    ruleTips: tips.map((t) => t.body),
  };
  let ai = null;
  const aiEnabled = await isAiEnabled();
  const key = `${req.userId}:${month}:${o.summary.spent}:${o.categories.length}`;
  if (aiEnabled && o.summary.spent > 0) {
    ai = insightCache.get(key) || (await writeInsights({ userId: req.userId, facts }));
    if (ai) insightCache.set(key, ai);
  }
  res.json({
    month, currency: cur, summary: o.summary, categories: o.categories, trend: o.trend,
    topMerchants: merchants.rows.map((r) => ({ merchant: r.merchant, total: Number(r.total), count: r.n })),
    biggest: big.rows.map((r) => ({ merchant: r.merchant, amount: Number(r.amount), date: new Date(r.date).toISOString().slice(0, 10) })),
    tips, ai, aiEnabled,
  });
}));

app.post("/chat", requireUser, limit("chat", 30, 60 * 60 * 1000), wrap(async (req, res) => {
  const q = String(req.body?.question || "").trim().slice(0, 400);
  if (!q) return bad(res, "Ask a question.");
  if (!(await isAiEnabled())) return res.json({ answer: "Ask Spendly is unavailable right now. Your Insights page has your full monthly breakdown." });
  const month = currentMonth();
  const [o, p] = await Promise.all([buildOverview(req.userId, month), buildOverview(req.userId, prevMonth(month))]);
  const cur = o.user.currency;
  const pack = (x) => ({ month: x.month, spent: fmtMoney(x.summary.spent, cur), income: fmtMoney(x.summary.income, cur), categories: x.categories.filter((c) => c.spent).map((c) => ({ name: c.name, spent: fmtMoney(c.spent, cur), budget: c.budget ? fmtMoney(c.budget, cur) : null })) });
  const facts = {
    today: today(), currency: cur, thisMonth: { ...pack(o), safeToSpendToday: fmtMoney(o.summary.safeToday, cur), forecast: fmtMoney(o.summary.forecast, cur), daysLeft: o.summary.daysLeft },
    lastMonth: pack(p), trend: o.trend.map((t) => ({ month: t.month, total: fmtMoney(t.total, cur) })), goals: o.goals.map((g) => ({ name: g.name, target: fmtMoney(g.target, cur), saved: fmtMoney(g.saved, cur), monthlyNeeded: fmtMoney(g.monthly, cur) })),
    upcomingBills: o.bills.map((b) => ({ name: b.name, amount: fmtMoney(b.amount, cur), due: b.nextDue })),
  };
  try {
    res.json({ answer: await askSpendly({ userId: req.userId, question: q, facts }) });
  } catch (e) {
    console.error("[chat]", e.message);
    res.json({ answer: "Sorry, I couldn't answer that right now. Please try again in a moment." });
  }
}));

// ---------------- admin ----------------
// Separate login; there is no link to it in the app. Open /admin on the web app directly.
app.post("/admin/login", limit("admin-login", 6, 15 * 60 * 1000), wrap(async (req, res) => {
  if (!adminConfigured) return bad(res, "Admin sign-in is unavailable.", 503);
  if (!checkAdmin(req.body?.email, req.body?.password)) return bad(res, "Email or password is incorrect.", 401);
  res.json({ token: signAdmin() });
}));

app.get("/admin/stats", requireAdmin, wrap(async (req, res) => {
  const [users, exp, rec, ai, files, daily] = await Promise.all([
    query("SELECT COUNT(*)::int AS n, COUNT(*) FILTER (WHERE created_at > now() - interval '7 days')::int AS week, COUNT(*) FILTER (WHERE last_seen > now() - interval '7 days')::int AS active, COUNT(*) FILTER (WHERE disabled)::int AS disabled FROM users"),
    query("SELECT COUNT(*)::int AS n FROM expenses"),
    query("SELECT COUNT(*)::int AS n FROM expenses WHERE source = 'receipt'"),
    query("SELECT feature, COUNT(*)::int AS calls, COALESCE(SUM(tokens_in),0)::int AS tin, COALESCE(SUM(tokens_out),0)::int AS tout, COUNT(*) FILTER (WHERE NOT ok)::int AS failed FROM ai_usage WHERE created_at > now() - interval '30 days' GROUP BY feature ORDER BY feature"),
    query("SELECT COUNT(*)::int AS n, COALESCE(SUM(size),0)::bigint AS bytes FROM files"),
    query("SELECT to_char(d, 'YYYY-MM-DD') AS day, (SELECT COUNT(*)::int FROM users WHERE created_at::date = d) AS signups FROM generate_series(current_date - 13, current_date, interval '1 day') d"),
  ]);
  const cfg = await aiSummary();
  res.json({
    users: users.rows[0], expenses: exp.rows[0].n, receipts: rec.rows[0].n, ai: ai.rows,
    files: { count: files.rows[0].n, bytes: Number(files.rows[0].bytes) }, signups: daily.rows,
    system: { ai: cfg.enabled, provider: cfg.provider, model: cfg.model, storage: r2Enabled ? "Cloudflare R2" : "Database" },
  });
}));

app.get("/admin/users", requireAdmin, wrap(async (req, res) => {
  const q = String(req.query.q || "").trim().toLowerCase();
  const page = Math.max(1, Number(req.query.page) || 1);
  const size = 25;
  const where = q ? "WHERE lower(u.email) LIKE $1 OR lower(u.name) LIKE $1" : "";
  const args = q ? [`%${q}%`] : [];
  const [list, count] = await Promise.all([
    query(
      `SELECT u.id, u.name, u.email, u.currency, u.created_at, u.last_seen, u.disabled, u.onboarded,
        (SELECT COUNT(*)::int FROM expenses e WHERE e.user_id = u.id) AS expenses,
        (SELECT COUNT(*)::int FROM files f WHERE f.user_id = u.id) AS receipts
       FROM users u ${where} ORDER BY u.created_at DESC LIMIT ${size} OFFSET ${(page - 1) * size}`,
      args
    ),
    query(`SELECT COUNT(*)::int AS n FROM users u ${where}`, args),
  ]);
  res.json({ users: list.rows, total: count.rows[0].n, page, pages: Math.max(1, Math.ceil(count.rows[0].n / size)) });
}));

app.patch("/admin/users/:id", requireAdmin, wrap(async (req, res) => {
  const id = Number(req.params.id);
  if (typeof req.body?.disabled !== "boolean") return bad(res, "Nothing to change.");
  const { rowCount } = await query("UPDATE users SET disabled = $2 WHERE id = $1", [id, req.body.disabled]);
  if (!rowCount) return bad(res, "User not found.", 404);
  res.json({ ok: true });
}));

app.delete("/admin/users/:id", requireAdmin, wrap(async (req, res) => {
  const id = Number(req.params.id);
  await deleteUserFiles(id);
  const { rows } = await query("DELETE FROM users WHERE id = $1 RETURNING firebase_uid", [id]);
  if (!rows.length) return bad(res, "User not found.", 404);
  await removeFirebaseUser(rows[0].firebase_uid);
  res.json({ ok: true });
}));

// Email: status, a test send, and confirming a sign-up by hand when the email doesn't arrive.
app.get("/admin/mail", requireAdmin, wrap(async (req, res) => {
  res.json({ ready: await mailReady(), resendKey: Boolean(process.env.RESEND_API_KEY), firebaseAdmin: Boolean(await getAdminAuth()), from: mailSender(), last: mailLog.last });
}));
app.post("/admin/mail/test", requireAdmin, limit("admin-mail", 10, 10 * 60 * 1000), wrap(async (req, res) => {
  const to = String(req.body?.to || "").trim();
  if (!/^\S+@\S+\.\S+$/.test(to)) return bad(res, "Enter a valid email address.");
  try {
    await sendTest(to);
    res.json({ ok: true });
  } catch (e) {
    noteMailError("Test email", e);
    res.status(502).json({ error: e.message });
  }
}));
app.post("/admin/confirm-email", requireAdmin, wrap(async (req, res) => {
  const email = String(req.body?.email || "").trim().toLowerCase();
  if (!email) return bad(res, "Enter the email address.");
  const auth = await getAdminAuth();
  if (!auth) return bad(res, "FIREBASE_SERVICE_ACCOUNT is not set on Railway, so emails can't be confirmed from here.", 503);
  try {
    const u = await auth.getUserByEmail(email);
    if (!u.emailVerified) await auth.updateUser(u.uid, { emailVerified: true });
    res.json({ ok: true, already: u.emailVerified, name: u.displayName || "" });
  } catch (e) {
    if (e.code === "auth/user-not-found" || e.errorInfo?.code === "auth/user-not-found") return bad(res, "No sign-up was found for this email.", 404);
    throw e;
  }
}));

// Android app settings the admin can change without a new release.
app.get("/admin/app", requireAdmin, wrap(async (req, res) => {
  res.json({ adsEnabled: (await getSettings()).ads_off !== "1" });
}));
app.put("/admin/app", requireAdmin, wrap(async (req, res) => {
  if (typeof req.body?.adsEnabled !== "boolean") return bad(res, "Nothing to change.");
  await saveSettings({ ads_off: req.body.adsEnabled ? null : "1" });
  res.json({ adsEnabled: req.body.adsEnabled });
}));

app.delete("/admin/usage", requireAdmin, wrap(async (req, res) => {
  await query("DELETE FROM ai_usage WHERE created_at < now() - interval '90 days'");
  res.json({ ok: true });
}));

// AI keys: paste any key; the provider and model are detected, and keys are used in order with automatic fallback.
const keyErr = (res, e) => res.status(e.status || 500).json({ error: e.status ? e.message : "Something went wrong. Please try again." });
app.get("/admin/ai", requireAdmin, wrap(async (req, res) => res.json({ keys: await listKeys() })));
app.post("/admin/ai/keys", requireAdmin, limit("admin-ai", 20, 10 * 60 * 1000), wrap(async (req, res) => {
  try { await addKey(req.body?.key, req.body?.model); res.status(201).json({ keys: await listKeys() }); } catch (e) { keyErr(res, e); }
}));
app.patch("/admin/ai/keys/:id", requireAdmin, wrap(async (req, res) => {
  try { await updateKey(req.params.id, req.body || {}); res.json({ keys: await listKeys() }); } catch (e) { keyErr(res, e); }
}));
app.delete("/admin/ai/keys/:id", requireAdmin, wrap(async (req, res) => {
  try { await removeKey(req.params.id); res.json({ keys: await listKeys() }); } catch (e) { keyErr(res, e); }
}));
app.post("/admin/ai/keys/:id/test", requireAdmin, limit("admin-ai", 20, 10 * 60 * 1000), wrap(async (req, res) => {
  try { const r = await testKey(req.params.id); res.json({ ...r, keys: await listKeys() }); } catch (e) { keyErr(res, e); }
}));

app.use((req, res) => res.status(404).json({ error: "Not found" }));
// eslint-disable-next-line no-unused-vars
app.use((err, req, res, next) => {
  if (err instanceof multer.MulterError) return bad(res, err.code === "LIMIT_FILE_SIZE" ? "That image is too large (8 MB max)." : err.message);
  console.error(err);
  res.status(500).json({ error: "Something went wrong. Please try again." });
});

const PORT = Number(process.env.PORT) || 8080;
migrate()
  .then(() => app.listen(PORT, "0.0.0.0", () => console.log(`Spendly API on ${PORT} · sign-in ${firebaseEnabled ? "on" : "off (set FIREBASE_PROJECT_ID)"} · admin ${adminConfigured ? "on" : "off (set ADMIN_EMAIL and ADMIN_PASSWORD)"} · storage ${r2Enabled ? "Cloudflare R2" : "database"}`)))
  .catch((e) => {
    console.error("Database setup failed:", e.message);
    process.exit(1);
  });
