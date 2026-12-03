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
