import crypto from "node:crypto";
import jwt from "jsonwebtoken";
import { query } from "./db.js";

const SECRET = process.env.JWT_SECRET;

export const signUser = (user) => jwt.sign({ sub: user.id, email: user.email }, SECRET, { expiresIn: "30d" });
export const signFile = (userId, fileId) => jwt.sign({ sub: userId, f: fileId }, SECRET, { expiresIn: "2h" });
export const verifyFile = (token) => jwt.verify(token, SECRET);

export async function requireUser(req, res, next) {
  const h = req.get("authorization") || "";
  const token = h.startsWith("Bearer ") ? h.slice(7) : null;
  if (!token) return res.status(401).json({ error: "Please sign in." });
  let p;
  try {
    p = jwt.verify(token, SECRET);
    if (!p.sub || p.f || p.adm) throw new Error("bad token");
  } catch {
    return res.status(401).json({ error: "Your session has expired. Please sign in again." });
  }
  try {
    const { rows } = await query("UPDATE users SET last_seen = now() WHERE id = $1 RETURNING disabled", [p.sub]);
    if (!rows.length) return res.status(401).json({ error: "This account no longer exists." });
    if (rows[0].disabled) return res.status(401).json({ error: "This account has been suspended. Please contact support." });
  } catch (e) {
    return next(e);
  }
  req.userId = p.sub;
  req.userEmail = p.email;
  return next();
}

// ---- Admin: a separate login (ADMIN_EMAIL + ADMIN_PASSWORD on Railway), not tied to a user account ----
const ADMIN_EMAIL = String(process.env.ADMIN_EMAIL || "").trim().toLowerCase();
const ADMIN_PASSWORD = String(process.env.ADMIN_PASSWORD || "");
export const adminConfigured = Boolean(ADMIN_EMAIL && ADMIN_PASSWORD);

const same = (a, b) => {
  const x = crypto.createHash("sha256").update(String(a)).digest();
  const y = crypto.createHash("sha256").update(String(b)).digest();
  return crypto.timingSafeEqual(x, y);
};
export function checkAdmin(email, password) {
  if (!adminConfigured) return false;
  const okEmail = same(String(email || "").trim().toLowerCase(), ADMIN_EMAIL);
  const okPass = same(password || "", ADMIN_PASSWORD);
  return okEmail && okPass;
}
export const signAdmin = () => jwt.sign({ adm: true, email: ADMIN_EMAIL }, SECRET, { expiresIn: "12h" });

export function requireAdmin(req, res, next) {
  const h = req.get("authorization") || "";
  const token = h.startsWith("Bearer ") ? h.slice(7) : null;
  try {
    const p = jwt.verify(token || "", SECRET);
    if (!p.adm || p.email !== ADMIN_EMAIL) throw new Error("not admin");
    return next();
  } catch {
    return res.status(401).json({ error: "Please sign in as admin." });
  }
}

/** Tiny in-memory rate limiter (per IP + key). */
const hits = new Map();
export const limit = (key, max, windowMs) => (req, res, next) => {
  const k = `${key}:${req.ip}`;
  const now = Date.now();
  const rec = hits.get(k) || { n: 0, t: now };
  if (now - rec.t > windowMs) {
    rec.n = 0;
    rec.t = now;
  }
  rec.n += 1;
  hits.set(k, rec);
  if (rec.n > max) return res.status(429).json({ error: "Too many requests. Please wait a minute and try again." });
  return next();
};
