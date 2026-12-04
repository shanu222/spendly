/**
 * AI with any number of API keys, from any of the supported providers. The admin pastes a key;
 * the provider and a working model are detected automatically. Keys are tried in priority order,
 * and if one fails (expired, out of credit, rate-limited or down) the next one is used.
 * AI_PROVIDER=mock returns fixed data (local testing only).
 */
import crypto from "node:crypto";
import { query } from "../db.js";
import { getSettings, saveSettings } from "./settings.js";

const OPENAI_STYLE = {
  openai: "https://api.openai.com/v1",
  deepseek: "https://api.deepseek.com/v1",
  gemini: "https://generativelanguage.googleapis.com/v1beta/openai",
  groq: "https://api.groq.com/openai/v1",
  openrouter: "https://openrouter.ai/api/v1",
  xai: "https://api.x.ai/v1",
};
export const PROVIDERS = {
  anthropic: { name: "Anthropic (Claude)", models: ["claude-sonnet-5-5", "claude-haiku-5-5", "claude-sonnet-4-5", "claude-haiku-4-5"] },
  openai: { name: "OpenAI", models: ["gpt-4o-mini", "gpt-4.1-mini", "gpt-4o"] },
  gemini: { name: "Google Gemini", models: ["gemini-2.5-flash", "gemini-2.0-flash", "gemini-1.5-flash"] },
  groq: { name: "Groq", models: ["qwen/qwen3.8-27b", "meta-models/muse-spark-open", "meta-llama/llama-4-scout-17b-16e-instruct", "meta-llama/llama-4-maverick-17b-128e-instruct", "qwen/qwen3.6-27b", "openai/gpt-oss-120b", "llama-3.3-70b-versatile"] },
  openrouter: { name: "OpenRouter", models: ["openai/gpt-4o-mini", "google/gemini-2.5-flash", "anthropic/claude-sonnet-4.5"] },
  xai: { name: "xAI (Grok)", models: ["grok-4.3", "grok-4", "grok-2-vision-1212", "grok-3-mini"] },
  deepseek: { name: "DeepSeek", models: ["deepseek-chat"] },
};
const GROQ_VISION = /qwen3\.8|muse-spark|llama-4-scout|llama-4-maverick|vision/i;
const canSeeImages = (provider, model) =>
  provider === "groq" ? GROQ_VISION.test(model) : provider !== "deepseek" && !/llama-3\.3|gpt-oss|grok-3-mini|deepseek/i.test(model);

/** Which providers a pasted key could belong to, most likely first. */
export function detectProviders(key) {
  const k = String(key || "").trim();
  if (k.startsWith("sk-ant-")) return ["anthropic"];
  if (k.startsWith("sk-or-")) return ["openrouter"];
  if (k.startsWith("gsk_")) return ["groq"];
  if (k.startsWith("xai-")) return ["xai"];
  if (k.startsWith("AIza")) return ["gemini"];
  if (k.startsWith("sk-")) return ["openai", "deepseek"];
  return ["openai", "openrouter", "gemini", "groq", "xai", "deepseek", "anthropic"];
}

// ---- key storage ----
async function loadKeys() {
  const s = await getSettings();
  let keys = [];
  try { keys = JSON.parse(s.ai_keys || "[]"); } catch { keys = []; }
  return Array.isArray(keys) ? keys : [];
}
const saveKeys = (keys) => saveSettings({ ai_keys: keys.length ? JSON.stringify(keys) : null });

/** Keys in priority order, including older single-key settings and Railway variables as last resorts. */
async function allKeys() {
  const s = await getSettings();
  const keys = await loadKeys();
  const extra = [
    [s.anthropic_key, "anthropic", "legacy-anthropic"], [s.openai_key, "openai", "legacy-openai"],
    [process.env.ANTHROPIC_API_KEY, "anthropic", "env-anthropic"], [process.env.OPENAI_API_KEY, "openai", "env-openai"],
  ];
  for (const [key, provider, id] of extra) if (key && !keys.some((k) => k.key === key)) keys.push({ id, key, provider, model: PROVIDERS[provider].models[0], fromServer: true });
  return keys;
}

// ---- health of each key (in memory; a failing key is skipped for a while, then tried again) ----
const health = new Map(); // id -> { ok, error, at, until }
const PAUSE = { invalid: 60, limit: 10, model: 60, down: 2 }; // minutes

function classify(status, message) {
  const m = String(message || "").toLowerCase();
  if (status === 401 || status === 403 || /invalid.*key|api key|unauthori|permission/.test(m)) return ["invalid", "Key rejected (expired, revoked or wrong)"];
  if (status === 402 || status === 429 || /quota|credit|billing|rate limit|insufficient/.test(m)) return ["limit", "Out of credit or rate-limited"];
  if (status === 404 || /model/.test(m)) return ["model", "Model not available for this key"];
  return ["down", status ? `Provider error (${status})` : "Couldn't reach the provider"];
}
class AiError extends Error {
  constructor(status, message) {
    const [kind, friendly] = classify(status, message);
    super(friendly);
    this.kind = kind;
    this.detail = String(message || "").slice(0, 200);
  }
}

async function callOne(k, { system, text, image, maxTokens = 1200 }) {
  let res;
  try {
    if (k.provider === "anthropic") {
      const content = [];
      if (image) content.push({ type: "image", source: { type: "base64", media_type: image.mime, data: image.base64 } });
      content.push({ type: "text", text });
      res = await fetch("https://api.anthropic.com/v1/messages", {
        method: "POST",
        headers: { "content-type": "application/json", "x-api-key": k.key, "anthropic-version": "2023-06-01" },
        body: JSON.stringify({ model: k.model, max_tokens: maxTokens, system, messages: [{ role: "user", content }] }),
        signal: AbortSignal.timeout(60_000),
      });
    } else {
      const content = [{ type: "text", text }];
      if (image) content.push({ type: "image_url", image_url: { url: `data:${image.mime};base64,${image.base64}` } });
      res = await fetch(`${OPENAI_STYLE[k.provider]}/chat/completions`, {
        method: "POST",
        headers: { "content-type": "application/json", authorization: `Bearer ${k.key}` },
        body: JSON.stringify({ model: k.model, max_tokens: maxTokens, messages: [{ role: "system", content: system }, { role: "user", content }] }),
        signal: AbortSignal.timeout(60_000),
      });
    }
  } catch (e) {
    throw new AiError(0, e.message);
  }
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new AiError(res.status, data?.error?.message || data?.message || JSON.stringify(data).slice(0, 200));
  if (k.provider === "anthropic") return { text: data.content?.map((c) => c.text || "").join("") || "", usage: { in: data.usage?.input_tokens, out: data.usage?.output_tokens } };
  return { text: data.choices?.[0]?.message?.content || "", usage: { in: data.usage?.prompt_tokens, out: data.usage?.completion_tokens } };
}

/** Tries each key in order; a failing key is noted and the next one is used. */
async function call(opts) {
  const keys = (await allKeys()).filter((k) => !opts.image || canSeeImages(k.provider, k.model));
  if (!keys.length) throw new Error("AI is not set up");
  const now = Date.now();
  const ready = keys.filter((k) => !(health.get(k.id)?.until > now));
  const order = ready.length ? [...ready, ...keys.filter((k) => !ready.includes(k))] : keys;
  let last;
  for (const k of order) {
    try {
      const out = await callOne(k, opts);
      health.set(k.id, { ok: true, at: new Date().toISOString() });
      return out;
    } catch (e) {
      last = e;
      health.set(k.id, { ok: false, error: e.message, detail: e.detail, at: new Date().toISOString(), until: Date.now() + (PAUSE[e.kind] || 2) * 60_000 });
      console.warn(`[ai] ${k.provider} key ${k.id} failed: ${e.detail || e.message}; trying the next key`);
    }
  }
  throw last;
}

const isMock = async () => (process.env.AI_PROVIDER || "").toLowerCase() === "mock" && !(await allKeys()).length;
export const isAiEnabled = async () => (await isMock()) || (await allKeys()).length > 0;

/** Short status for the admin overview. */
export async function aiSummary() {
  const keys = await allKeys();
  const first = keys.find((k) => health.get(k.id)?.ok !== false) || keys[0];
  return { enabled: (await isMock()) || keys.length > 0, keys: keys.length, provider: first ? PROVIDERS[first.provider].name : null, model: first?.model || null };
}

// ---- admin: manage keys ----
const mask = (k) => (k.length > 12 ? `${k.slice(0, 6)}…${k.slice(-4)}` : "••••");
export async function listKeys() {
  return (await allKeys()).map((k) => ({
    id: k.id, provider: k.provider, providerName: PROVIDERS[k.provider].name, model: k.model, key: mask(k.key),
    images: canSeeImages(k.provider, k.model), fromServer: Boolean(k.fromServer), addedAt: k.addedAt || null,
    status: health.get(k.id) ? { ok: health.get(k.id).ok, error: health.get(k.id).error || null, at: health.get(k.id).at } : null,
  }));
}

/** Finds the provider and a working model for a key with tiny test requests. */
async function probe(key, provider, model) {
  const providers = provider ? [provider] : detectProviders(key);
  let last;
  for (const p of providers) {
    for (const m of model ? [model] : PROVIDERS[p].models) {
      try {
        await callOne({ key, provider: p, model: m }, { system: "Reply with the single word OK.", text: "Say OK.", maxTokens: 10 });
        return { provider: p, model: m };
      } catch (e) {
        last = e;
        if (e.kind === "invalid" && providers.length > 1) break; // wrong provider: try the next one
        if (e.kind !== "model") break; // key problem, not a model problem
      }
    }
  }
  throw last || new Error("Couldn't use this key");
}

export async function addKey(raw, model) {
  const key = String(raw || "").trim().replace(/^Bearer\s+/i, "");
  if (key.length < 16) throw Object.assign(new Error("That doesn't look like an API key."), { status: 400 });
  const keys = await loadKeys();
  if (keys.some((k) => k.key === key)) throw Object.assign(new Error("This key is already added."), { status: 400 });
  let found;
  try {
    found = await probe(key, null, String(model || "").trim() || null);
  } catch (e) {
    throw Object.assign(new Error(`${e.message}. The key was not added.`), { status: 400 });
  }
  const k = { id: crypto.randomUUID().slice(0, 8), key, provider: found.provider, model: found.model, addedAt: new Date().toISOString() };
  keys.push(k);
  await saveKeys(keys);
  health.set(k.id, { ok: true, at: new Date().toISOString() });
  return k;
}

export async function updateKey(id, { move, model }) {
  const keys = await loadKeys();
  const i = keys.findIndex((k) => k.id === id);
  if (i < 0) throw Object.assign(new Error("Key not found."), { status: 404 });
  if (move === "up" && i > 0) [keys[i - 1], keys[i]] = [keys[i], keys[i - 1]];
  if (move === "down" && i < keys.length - 1) [keys[i + 1], keys[i]] = [keys[i], keys[i + 1]];
  if (model !== undefined) {
    const m = String(model || "").trim();
    const found = await probe(keys[i].key, keys[i].provider, m || null).catch((e) => { throw Object.assign(new Error(`${e.message}. Model not changed.`), { status: 400 }); });
    keys[i].model = found.model;
    health.set(id, { ok: true, at: new Date().toISOString() });
  }
  await saveKeys(keys);
}

export async function removeKey(id) {
  const keys = await loadKeys();
  const left = keys.filter((k) => k.id !== id);
  if (left.length === keys.length) throw Object.assign(new Error("Key not found."), { status: 404 });
  await saveKeys(left);
  health.delete(id);
}

export async function testKey(id) {
  const k = (await allKeys()).find((x) => x.id === id);
  if (!k) throw Object.assign(new Error("Key not found."), { status: 404 });
  try {
    await callOne(k, { system: "Reply with the single word OK.", text: "Say OK.", maxTokens: 10 });
    health.set(id, { ok: true, at: new Date().toISOString() });
    return { ok: true, message: "Working" };
  } catch (e) {
    health.set(id, { ok: false, error: e.message, at: new Date().toISOString(), until: Date.now() + (PAUSE[e.kind] || 2) * 60_000 });
    return { ok: false, message: e.message };
  }
}

async function log(userId, feature, usage, ok) {
  try {
    await query("INSERT INTO ai_usage (user_id, feature, tokens_in, tokens_out, ok) VALUES ($1,$2,$3,$4,$5)", [userId, feature, usage?.in || 0, usage?.out || 0, ok]);
  } catch {
    /* logging must never break a request */
  }
}

const parseJson = (s) => {
  const m = String(s).match(/\{[\s\S]*\}/);
  return m ? JSON.parse(m[0]) : null;
};

const RECEIPT_SYSTEM = `You read receipts, invoices and screenshots of payments (bank apps, card SMS, mobile wallets such as JazzCash or Easypaisa).
Return ONLY one JSON object, no prose, with exactly these keys:
{"merchant": string|null, "date": "YYYY-MM-DD"|null, "currency": string|null, "subtotal": number|null, "tax": number|null, "discount": number|null, "total": number|null,
 "payment_method": "cash"|"card"|"bank_transfer"|"wallet"|"unknown", "category": string, "items": [{"name": string, "qty": number, "amount": number}],
 "is_payment_screenshot": boolean, "confidence": {"total": number, "date": number, "merchant": number, "category": number}, "notes": string}
Rules: amounts are plain numbers in the receipt's currency (no symbols, no thousands separators). "total" is the final amount paid.
"category" must be exactly one of the categories given. Confidence values are 0 to 1. If the image is not a receipt or payment, set total to null and explain in notes.`;

export async function readReceipt({ userId, image, categories, currency, today }) {
  if (await isMock()) {
    return {
      merchant: "Metro Cash & Carry",
      date: today,
      currency,
      subtotal: 4180,
      tax: 320,
      discount: 0,
      total: 4500,
      payment_method: "card",
      category: categories.find((c) => /grocer/i.test(c)) || categories[0],
      items: [
        { name: "Basmati rice 5kg", qty: 1, amount: 2650 },
        { name: "Cooking oil 1L", qty: 2, amount: 1100 },
        { name: "Eggs (dozen)", qty: 1, amount: 430 },
      ],
      is_payment_screenshot: false,
      confidence: { total: 0.97, date: 0.9, merchant: 0.95, category: 0.62 },
      notes: "",
    };
  }
  try {
    const out = await call({
      system: RECEIPT_SYSTEM,
      image,
      text: `Categories: ${categories.join(", ")}.\nThe user's currency is ${currency}. Today is ${today}. Read this receipt.`,
    });
    const json = parseJson(out.text);
    await log(userId, "receipt", out.usage, Boolean(json));
    return json;
  } catch (err) {
    await log(userId, "receipt", null, false);
    throw err;
  }
}

/** Writes a short monthly summary and tips from figures computed by the API (the AI never does the maths). */
export async function writeInsights({ userId, facts }) {
  if (await isMock()) return null;
  try {
    const out = await call({
      system:
        "You are Spendly, a friendly, practical money coach. Use only the numbers given; never invent or recalculate figures. Write in plain, warm English. Return ONLY JSON: {\"headline\": string (max 12 words), \"summary\": string (2-3 sentences), \"tips\": [{\"title\": string, \"body\": string}] (max 3)}.",
      text: `Here are this user's figures as JSON (amounts already formatted):\n${JSON.stringify(facts)}`,
      maxTokens: 700,
    });
    const json = parseJson(out.text);
    await log(userId, "insights", out.usage, Boolean(json));
    return json;
  } catch {
    await log(userId, "insights", null, false);
    return null;
  }
}

/** Answers a question about the user's own spending from a compact data snapshot. */
export async function askSpendly({ userId, question, facts }) {
  if (await isMock()) return `Based on your data, here's what I found about "${question}": you've spent ${facts.thisMonth?.spent} this month.`;
  const out = await call({
    system:
      "You are Spendly, a money assistant. Answer the user's question using ONLY the data provided. Quote amounts exactly as given. If the data doesn't contain the answer, say what you can tell and what's missing. Keep answers under 120 words. Give general guidance only, not regulated financial advice.",
    text: `Data:\n${JSON.stringify(facts)}\n\nQuestion: ${question}`,
    maxTokens: 400,
  });
  await log(userId, "chat", out.usage, true);
  return out.text.trim();
}

