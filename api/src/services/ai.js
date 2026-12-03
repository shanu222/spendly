/**
 * AI provider wrapper. Supports Anthropic (default) and OpenAI, chosen with AI_PROVIDER.
 * Without an API key, receipt reading is unavailable and insights fall back to rule-based tips.
 * AI_PROVIDER=mock returns fixed data (for local testing only).
 */
import { query } from "../db.js";
import { getSettings } from "./settings.js";

const DEFAULT_MODEL = { anthropic: "claude-sonnet-5-5", openai: "gpt-4o-mini" };

/** Current AI setup: admin settings first, then Railway variables. */
export async function aiConfig() {
  const s = await getSettings();
  const anthropicKey = s.anthropic_key || process.env.ANTHROPIC_API_KEY || "";
  const openaiKey = s.openai_key || process.env.OPENAI_API_KEY || "";
  let provider = (s.ai_provider || process.env.AI_PROVIDER || "").toLowerCase();
  if (!["anthropic", "openai", "mock"].includes(provider)) provider = openaiKey && !anthropicKey ? "openai" : "anthropic";
  const key = provider === "openai" ? openaiKey : provider === "anthropic" ? anthropicKey : "";
  const model = s.ai_model || process.env.AI_MODEL || DEFAULT_MODEL[provider] || "";
  return {
    provider, key, model, anthropicKey, openaiKey,
    enabled: provider === "mock" || Boolean(key),
    source: { anthropic: s.anthropic_key ? "admin" : process.env.ANTHROPIC_API_KEY ? "railway" : null, openai: s.openai_key ? "admin" : process.env.OPENAI_API_KEY ? "railway" : null },
  };
}
export const isAiEnabled = async () => (await aiConfig()).enabled;

async function log(userId, feature, usage, ok) {
  try {
    await query("INSERT INTO ai_usage (user_id, feature, tokens_in, tokens_out, ok) VALUES ($1,$2,$3,$4,$5)", [userId, feature, usage?.in || 0, usage?.out || 0, ok]);
  } catch {
    /* logging must never break a request */
  }
}

async function call({ system, text, image, maxTokens = 1200 }, cfgOverride) {
  const { provider, key: KEY, model: MODEL } = cfgOverride || (await aiConfig());
  if (provider === "anthropic") {
    const content = [];
    if (image) content.push({ type: "image", source: { type: "base64", media_type: image.mime, data: image.base64 } });
    content.push({ type: "text", text });
    const res = await fetch("https://api.anthropic.com/v1/messages", {
      method: "POST",
      headers: { "content-type": "application/json", "x-api-key": KEY, "anthropic-version": "2023-06-01" },
      body: JSON.stringify({ model: MODEL, max_tokens: maxTokens, system, messages: [{ role: "user", content }] }),
    });
    const data = await res.json();
    if (!res.ok) throw new Error(data?.error?.message || `AI error ${res.status}`);
    return { text: data.content?.map((c) => c.text || "").join("") || "", usage: { in: data.usage?.input_tokens, out: data.usage?.output_tokens } };
  }
  const content = [{ type: "text", text }];
  if (image) content.push({ type: "image_url", image_url: { url: `data:${image.mime};base64,${image.base64}` } });
  const res = await fetch("https://api.openai.com/v1/chat/completions", {
    method: "POST",
    headers: { "content-type": "application/json", authorization: `Bearer ${KEY}` },
    body: JSON.stringify({ model: MODEL, max_tokens: maxTokens, messages: [{ role: "system", content: system }, { role: "user", content }] }),
  });
  const data = await res.json();
  if (!res.ok) throw new Error(data?.error?.message || `AI error ${res.status}`);
  return { text: data.choices?.[0]?.message?.content || "", usage: { in: data.usage?.prompt_tokens, out: data.usage?.completion_tokens } };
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
  if ((await aiConfig()).provider === "mock") {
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
  if ((await aiConfig()).provider === "mock") return null;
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
  if ((await aiConfig()).provider === "mock") return `Based on your data, here's what I found about "${question}": you've spent ${facts.thisMonth?.spent} this month.`;
  const out = await call({
    system:
      "You are Spendly, a money assistant. Answer the user's question using ONLY the data provided. Quote amounts exactly as given. If the data doesn't contain the answer, say what you can tell and what's missing. Keep answers under 120 words. Give general guidance only, not regulated financial advice.",
    text: `Data:\n${JSON.stringify(facts)}\n\nQuestion: ${question}`,
    maxTokens: 400,
  });
  await log(userId, "chat", out.usage, true);
  return out.text.trim();
}

/** Sends a tiny request to check that a key and model work. */
export async function testAi(cfg) {
  if (cfg.provider === "mock") return "Test mode: no real AI is called.";
  if (!cfg.key) throw new Error(`No ${cfg.provider === "openai" ? "OpenAI" : "Anthropic"} key is set.`);
  const out = await call({ system: "Reply with the single word OK.", text: "Say OK.", maxTokens: 10 }, cfg);
  return out.text.trim() || "OK";
}
