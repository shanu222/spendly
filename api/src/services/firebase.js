/**
 * Verifies Firebase Authentication ID tokens (email + Google sign-in) using Google's public keys.
 * Needs only FIREBASE_PROJECT_ID; no service-account file.
 */
import { createRemoteJWKSet, jwtVerify } from "jose";

const PROJECT_ID = process.env.FIREBASE_PROJECT_ID || "";
const JWKS_URL = process.env.FIREBASE_JWKS_URL || "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
const jwks = createRemoteJWKSet(new URL(JWKS_URL), { cooldownDuration: 30_000, cacheMaxAge: 6 * 60 * 60 * 1000 });

export const firebaseEnabled = Boolean(PROJECT_ID);

export async function verifyIdToken(idToken) {
  const { payload } = await jwtVerify(String(idToken || ""), jwks, {
    issuer: `https://securetoken.google.com/${PROJECT_ID}`,
    audience: PROJECT_ID,
    algorithms: ["RS256"],
  });
  if (!payload.sub || !payload.email) throw new Error("Token has no user or email");
  return {
    uid: payload.sub,
    email: String(payload.email).toLowerCase(),
    emailVerified: payload.email_verified === true,
    name: payload.name || "",
    provider: payload.firebase?.sign_in_provider || "password",
  };
}

// ---- Firebase Admin (optional): lets the server send its own branded emails and tidy up accounts ----
let adminAuth = null;
export async function getAdminAuth() {
  if (adminAuth !== null) return adminAuth || null;
  const raw = process.env.FIREBASE_SERVICE_ACCOUNT || "";
  if (!raw) { adminAuth = false; return null; }
  try {
    const json = JSON.parse(raw.trim().startsWith("{") ? raw : Buffer.from(raw, "base64").toString("utf8"));
    if (json.private_key) json.private_key = json.private_key.replace(/\\n/g, "\n");
    const { initializeApp, cert, getApps } = await import("firebase-admin/app");
    const { getAuth } = await import("firebase-admin/auth");
    const app = getApps()[0] || initializeApp({ credential: cert(json), projectId: json.project_id || PROJECT_ID });
    adminAuth = getAuth(app);
  } catch (e) {
    console.error("[firebase-admin] FIREBASE_SERVICE_ACCOUNT could not be read:", e.message);
    adminAuth = false;
  }
  return adminAuth || null;
}
