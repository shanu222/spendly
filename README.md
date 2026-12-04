# Spendly

AI expense tracker: scan receipts and payment screenshots, track spending, set budgets and goals,
and get plain-language advice on where to save.

| Part | Folder | Hosting |
| --- | --- | --- |
| Web app (React + Vite + Tailwind) | `web/` | Vercel |
| API (Node.js + Express + PostgreSQL) | `api/` | Railway |
| Receipt images | Cloudflare R2 (optional) | Cloudflare |

## Features

- Sign in with Google, or with email and password (a real confirmation email is sent before the account opens; password reset by email)
- Three-step onboarding (currency, income, categories, first budget)
- Add expenses by photo, PDF or screenshot (bank, card, wallet) — AI fills in amount, shop, date,
  items and category; uncertain fields are highlighted for review; duplicate and total checks
- Learns your categories per shop
- Dashboard: safe-to-spend today, month total, budget ring, forecast, category breakdown, daily chart, upcoming bills
- Spending list with search, category filter, month picker and CSV export
- Insights: monthly summary, category and 6-month charts, top shops, biggest expenses, saving tips, “Ask Spendly” chat
- Budgets per category, savings goals with monthly plan, bills and subscriptions with “mark as paid”
- Settings: profile, currency, income, custom categories, password, export, delete account
- Private admin panel at `/admin` (not linked anywhere): usage overview, suspend or delete users, add AI keys from any provider (Anthropic, OpenAI, Gemini, Groq, OpenRouter, xAI, DeepSeek) with automatic fallback
- Installable on phones (PWA). Money is stored as integers in minor units.

## Run locally

```bash
# API
cd api && npm install
DATABASE_URL=postgres://... JWT_SECRET=$(openssl rand -hex 32) AI_PROVIDER=mock PORT=8899 npm start

# Web
cd web && npm install
VITE_API_URL=http://localhost:8899 npm run dev
```

`AI_PROVIDER=mock` returns a sample receipt so you can try the flow without an AI key.
Tests: `cd api && npm test`.

## Deploy

**Railway (API)**
1. New project → Deploy from GitHub → this repo. Settings → Root Directory: `api`.
2. Add a PostgreSQL database to the project.
3. Variables: see `api/.env.example` (`DATABASE_URL`, `JWT_SECRET`, `ALLOWED_ORIGINS`, `PUBLIC_API_URL`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `FIREBASE_PROJECT_ID`, R2). AI keys are added from the admin panel.
4. Settings → Networking → Generate Domain. Check `https://<domain>/health`.

**Vercel (web)**
1. New project → this repo. Root Directory: `web`. Framework: Vite.
2. Environment variable `VITE_API_URL` = the Railway domain. Deploy.
3. Put the Vercel URL in Railway's `ALLOWED_ORIGINS`.

**Firebase Authentication**
In the Firebase console: Authentication → Sign-in method → enable Email/Password and Google.
Authentication → Settings → Authorized domains → add your Vercel domain.

**Cloudflare R2 (optional)**
Create a private bucket (e.g. `spendly-receipts`) and an R2 API token with Object Read & Write
on it; add the `R2_*` variables on Railway. The API uploads to and reads from R2 itself, so the
bucket needs no CORS settings and stays private.

## Android later

The web app is mobile-first and installable. To ship to Google Play, wrap `web/` with Capacitor
(`npx cap add android`); the API already accepts requests from `capacitor://localhost`.
