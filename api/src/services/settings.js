/**
 * App-wide settings the admin can change without redeploying (AI provider, keys, model).
 * Secret values are encrypted at rest with AES-256-GCM, using a key derived from JWT_SECRET.
 */
import crypto from "node:crypto";
import { query } from "../db.js";

const KEY = crypto.createHash("sha256").update(`spendly-settings:${process.env.JWT_SECRET || ""}`).digest();
const SECRET_KEYS = new Set(["anthropic_key", "openai_key", "ai_keys"]);

function encrypt(text) {
  const iv = crypto.randomBytes(12);
  const c = crypto.createCipheriv("aes-256-gcm", KEY, iv);
  const enc = Buffer.concat([c.update(text, "utf8"), c.final()]);
  return `v1:${iv.toString("base64")}:${c.getAuthTag().toString("base64")}:${enc.toString("base64")}`;
}
function decrypt(value) {
  try {
    const [v, iv, tag, data] = value.split(":");
    if (v !== "v1") return null;
    const d = crypto.createDecipheriv("aes-256-gcm", KEY, Buffer.from(iv, "base64"));
    d.setAuthTag(Buffer.from(tag, "base64"));
    return Buffer.concat([d.update(Buffer.from(data, "base64")), d.final()]).toString("utf8");
  } catch {
    return null; // JWT_SECRET changed: the admin needs to enter the key again
  }
}

let cache = null;
let cachedAt = 0;

export async function getSettings() {
  if (cache && Date.now() - cachedAt < 30_000) return cache;
  const out = {};
  try {
    const { rows } = await query("SELECT key, value FROM app_settings");
    for (const r of rows) out[r.key] = SECRET_KEYS.has(r.key) && r.value ? decrypt(r.value) : r.value;
  } catch {
    /* table not ready yet */
  }
  cache = out;
  cachedAt = Date.now();
  return out;
}

/** Saves the given keys. An empty string or null removes the setting (falls back to Railway variables). */
export async function saveSettings(values) {
  for (const [key, raw] of Object.entries(values)) {
    if (raw === undefined) continue;
    const v = raw === null ? "" : String(raw).trim();
    if (!v) await query("DELETE FROM app_settings WHERE key = $1", [key]);
    else
      await query(
        "INSERT INTO app_settings (key, value, updated_at) VALUES ($1,$2,now()) ON CONFLICT (key) DO UPDATE SET value = EXCLUDED.value, updated_at = now()",
        [key, SECRET_KEYS.has(key) ? encrypt(v) : v]
      );
  }
  cache = null;
}

export const mask = (k) => (k ? `${k.slice(0, 7)}…${k.slice(-4)}` : null);
