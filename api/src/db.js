import pg from "pg";

const { Pool } = pg;
// Return DATE columns as plain "YYYY-MM-DD" strings (no timezone shifts).
pg.types.setTypeParser(1082, (v) => v);
const connectionString = process.env.DATABASE_URL;
const useSsl = /sslmode=require/.test(connectionString || "") || process.env.DATABASE_SSL === "true";

export const pool = new Pool({ connectionString, ssl: useSsl ? { rejectUnauthorized: false } : false, max: 10 });
export const query = (text, params) => pool.query(text, params);

/** Default categories every new user starts with (they can rename, recolour or hide them). */
export const DEFAULT_CATEGORIES = [
  ["Groceries", "shopping-basket", "#16A34A"],
  ["Eating out", "utensils", "#F97316"],
  ["Transport & fuel", "car", "#0EA5E9"],
  ["Bills & utilities", "zap", "#EAB308"],
  ["Rent & home", "home", "#8B5CF6"],
  ["Shopping", "shopping-bag", "#EC4899"],
  ["Health", "heart-pulse", "#EF4444"],
  ["Education", "graduation-cap", "#6366F1"],
  ["Entertainment", "clapperboard", "#14B8A6"],
  ["Subscriptions", "repeat", "#A855F7"],
  ["Travel", "plane", "#06B6D4"],
  ["Family & gifts", "gift", "#F43F5E"],
  ["Business", "briefcase", "#64748B"],
  ["Other", "circle-dashed", "#94A3B8"],
];

export async function migrate() {
  await query(`
    CREATE TABLE IF NOT EXISTS users (
      id SERIAL PRIMARY KEY,
      name TEXT NOT NULL,
      email TEXT UNIQUE NOT NULL,
      password_hash TEXT NOT NULL,
      currency TEXT NOT NULL DEFAULT 'PKR',
      monthly_income BIGINT NOT NULL DEFAULT 0,
      onboarded BOOLEAN NOT NULL DEFAULT false,
      created_at TIMESTAMPTZ NOT NULL DEFAULT now()
    );
    CREATE TABLE IF NOT EXISTS categories (
      id SERIAL PRIMARY KEY,
      user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      name TEXT NOT NULL,
      icon TEXT NOT NULL DEFAULT 'circle',
      color TEXT NOT NULL DEFAULT '#94A3B8',
      archived BOOLEAN NOT NULL DEFAULT false,
      sort INTEGER NOT NULL DEFAULT 0
    );
    CREATE INDEX IF NOT EXISTS categories_user ON categories(user_id);
    CREATE TABLE IF NOT EXISTS files (
      id TEXT PRIMARY KEY,
      user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      mime TEXT NOT NULL,
      size BIGINT NOT NULL DEFAULT 0,
      storage TEXT NOT NULL DEFAULT 'db',
      r2_key TEXT,
      data BYTEA,
      created_at TIMESTAMPTZ NOT NULL DEFAULT now()
    );
    CREATE TABLE IF NOT EXISTS expenses (
      id SERIAL PRIMARY KEY,
      user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      amount BIGINT NOT NULL,
      date DATE NOT NULL,
      merchant TEXT,
      note TEXT,
      category_id INTEGER REFERENCES categories(id) ON DELETE SET NULL,
      payment_method TEXT NOT NULL DEFAULT 'cash',
      source TEXT NOT NULL DEFAULT 'manual',
      file_id TEXT REFERENCES files(id) ON DELETE SET NULL,
      items JSONB NOT NULL DEFAULT '[]',
      bill_id INTEGER,
      created_at TIMESTAMPTZ NOT NULL DEFAULT now()
    );
    CREATE INDEX IF NOT EXISTS expenses_user_date ON expenses(user_id, date DESC);
    CREATE TABLE IF NOT EXISTS budgets (
      id SERIAL PRIMARY KEY,
      user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      category_id INTEGER NOT NULL REFERENCES categories(id) ON DELETE CASCADE,
      amount BIGINT NOT NULL,
      UNIQUE (user_id, category_id)
    );
    CREATE TABLE IF NOT EXISTS goals (
      id SERIAL PRIMARY KEY,
      user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      name TEXT NOT NULL,
      target BIGINT NOT NULL,
      saved BIGINT NOT NULL DEFAULT 0,
      target_date DATE,
      emoji TEXT NOT NULL DEFAULT '🎯',
      created_at TIMESTAMPTZ NOT NULL DEFAULT now()
    );
    CREATE TABLE IF NOT EXISTS bills (
      id SERIAL PRIMARY KEY,
      user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      name TEXT NOT NULL,
      amount BIGINT NOT NULL,
      category_id INTEGER REFERENCES categories(id) ON DELETE SET NULL,
      frequency TEXT NOT NULL DEFAULT 'monthly',
      next_due DATE NOT NULL,
      active BOOLEAN NOT NULL DEFAULT true
    );
    CREATE TABLE IF NOT EXISTS merchant_rules (
      user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
      merchant_key TEXT NOT NULL,
      category_id INTEGER NOT NULL REFERENCES categories(id) ON DELETE CASCADE,
      PRIMARY KEY (user_id, merchant_key)
    );
    CREATE TABLE IF NOT EXISTS ai_usage (
      id SERIAL PRIMARY KEY,
      user_id INTEGER REFERENCES users(id) ON DELETE SET NULL,
      feature TEXT NOT NULL,
      tokens_in INTEGER NOT NULL DEFAULT 0,
      tokens_out INTEGER NOT NULL DEFAULT 0,
      ok BOOLEAN NOT NULL DEFAULT true,
      created_at TIMESTAMPTZ NOT NULL DEFAULT now()
    );
    CREATE TABLE IF NOT EXISTS app_settings (
      key TEXT PRIMARY KEY,
      value TEXT,
      updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
    );
    ALTER TABLE users ADD COLUMN IF NOT EXISTS disabled BOOLEAN NOT NULL DEFAULT false;
    ALTER TABLE users ADD COLUMN IF NOT EXISTS last_seen TIMESTAMPTZ;
    ALTER TABLE users ALTER COLUMN password_hash DROP NOT NULL;
    ALTER TABLE users ADD COLUMN IF NOT EXISTS firebase_uid TEXT UNIQUE;
    ALTER TABLE users ADD COLUMN IF NOT EXISTS auth_provider TEXT;
  `);
}

export async function seedCategories(userId, client = pool) {
  const values = DEFAULT_CATEGORIES.map((_, i) => `($1, $${i * 3 + 2}, $${i * 3 + 3}, $${i * 3 + 4}, ${i})`).join(",");
  await client.query(`INSERT INTO categories (user_id, name, icon, color, sort) VALUES ${values}`, [userId, ...DEFAULT_CATEGORIES.flat()]);
}
