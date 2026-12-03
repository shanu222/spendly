import jwt from "jsonwebtoken";

const SECRET = process.env.JWT_SECRET;

export const signUser = (user) => jwt.sign({ sub: user.id, email: user.email }, SECRET, { expiresIn: "30d" });
export const signFile = (userId, fileId) => jwt.sign({ sub: userId, f: fileId }, SECRET, { expiresIn: "2h" });
export const verifyFile = (token) => jwt.verify(token, SECRET);

export function requireUser(req, res, next) {
  const h = req.get("authorization") || "";
  const token = h.startsWith("Bearer ") ? h.slice(7) : null;
  if (!token) return res.status(401).json({ error: "Please sign in." });
  try {
    const p = jwt.verify(token, SECRET);
    if (!p.sub || p.f) throw new Error("bad token");
    req.userId = p.sub;
    req.userEmail = p.email;
    return next();
  } catch {
    return res.status(401).json({ error: "Your session has expired. Please sign in again." });
  }
}

const ADMINS = (process.env.ADMIN_EMAILS || "").split(",").map((s) => s.trim().toLowerCase()).filter(Boolean);
export function requireAdmin(req, res, next) {
  if (!ADMINS.includes(String(req.userEmail || "").toLowerCase())) return res.status(403).json({ error: "Admins only." });
  return next();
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
