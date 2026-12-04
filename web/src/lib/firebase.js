import { initializeApp } from "firebase/app";
import {
  GoogleAuthProvider, createUserWithEmailAndPassword, getAdditionalUserInfo, getAuth, getRedirectResult,
  sendEmailVerification, sendPasswordResetEmail, signInWithEmailAndPassword, signInWithPopup, signInWithRedirect,
  signOut, updateProfile,
} from "firebase/auth";
import { api } from "./api";

// Public web config (safe to ship in the browser). Can be overridden with VITE_FIREBASE_* variables.
const env = import.meta.env;
const config = {
  apiKey: env.VITE_FIREBASE_API_KEY || "AIzaSyCHcaJgbuCzCpoA4S4M4eWP4u_mL3V2aQQ",
  // On the live site, Google sign-in runs through this same domain (proxied to Firebase in vercel.json),
  // so it keeps working in browsers that block third-party storage or pop-ups.
  authDomain: env.VITE_FIREBASE_AUTH_DOMAIN || (/^(localhost|127\.)/.test(window.location.hostname) ? "spendly-c664c.firebaseapp.com" : window.location.host),
  projectId: env.VITE_FIREBASE_PROJECT_ID || "spendly-c664c",
  storageBucket: env.VITE_FIREBASE_STORAGE_BUCKET || "spendly-c664c.firebasestorage.app",
  messagingSenderId: env.VITE_FIREBASE_MESSAGING_SENDER_ID || "1045396914153",
  appId: env.VITE_FIREBASE_APP_ID || "1:1045396914153:web:2fd398d45b2a25a2a15578",
};

const app = initializeApp(config);
export const auth = getAuth(app);
auth.useDeviceLanguage();

const google = new GoogleAuthProvider();
google.setCustomParameters({ prompt: "select_account" });

const verifyLink = () => ({ url: `${window.location.origin}/login?verified=1` });

/** Plain-language messages for sign-in problems. */
export function authMessage(err) {
  const code = err?.code || "";
  const map = {
    "auth/invalid-credential": "Email or password is incorrect.",
    "auth/wrong-password": "Email or password is incorrect.",
    "auth/user-not-found": "Email or password is incorrect.",
    "auth/invalid-email": "Please enter a valid email address.",
    "auth/email-already-in-use": "An account with this email already exists. Try signing in.",
    "auth/weak-password": "Use at least 8 characters for your password.",
    "auth/too-many-requests": "Too many attempts. Please wait a few minutes and try again.",
    "auth/network-request-failed": "Can't connect right now. Check your internet connection.",
    "auth/popup-closed-by-user": "",
    "auth/popup-blocked": "Your browser blocked the Google window. Please allow pop-ups for this site and try again.",
    "auth/unauthorized-domain": "Google sign-in isn't available on this address. Please use the main Spendly website.",
    "auth/cancelled-popup-request": "",
    "auth/user-disabled": "This account has been suspended. Please contact support.",
    "auth/account-exists-with-different-credential": "This email is already registered with a different sign-in method.",
    "auth/requires-recent-login": "For your security, please sign in again and retry.",
  };
  if (code in map) return map[code];
  if (err?.friendly) return err.message;
  return err?.status ? err.message : "Something went wrong. Please try again.";
}

const friendly = (message) => Object.assign(new Error(message), { friendly: true });
const USE_GOOGLE = "This email is registered with Google. Please use Continue with Google.";

/** The sign-in method already used for this email: "password", "google.com" or null. */
async function methodFor(email) {
  try {
    return (await api("/auth/method", { method: "POST", body: { email }, token: "" })).method;
  } catch {
    return null;
  }
}

/** Sends the confirmation email: Spendly's branded email first, Firebase's own as a fallback. */
export async function sendVerification(user, name) {
  try {
    await api("/auth/send-verification", { method: "POST", body: { idToken: await user.getIdToken(), name }, token: "" });
  } catch (e) {
    if (e.status === 429) throw friendly("Please wait a few minutes before asking for another email.");
    await sendEmailVerification(user, verifyLink());
  }
}

export async function emailSignUp(name, email, password) {
  if ((await methodFor(email)) === "google.com") throw friendly(USE_GOOGLE);
  let cred;
  try {
    cred = await createUserWithEmailAndPassword(auth, email, password);
  } catch (e) {
    if (e?.code === "auth/email-already-in-use" && (await methodFor(email)) === "google.com") throw friendly(USE_GOOGLE);
    throw e;
  }
  if (name) await updateProfile(cred.user, { displayName: name });
  await sendVerification(cred.user, name);
  return cred.user;
}

export async function emailSignIn(email, password) {
  try {
    return (await signInWithEmailAndPassword(auth, email, password)).user;
  } catch (e) {
    if (["auth/invalid-credential", "auth/wrong-password", "auth/user-not-found"].includes(e?.code) && (await methodFor(email)) === "google.com") throw friendly(USE_GOOGLE);
    throw e;
  }
}

export const resendVerification = (name) => auth.currentUser && sendVerification(auth.currentUser, name);

export async function resetPassword(email) {
  try {
    const r = await api("/auth/send-reset", { method: "POST", body: { email }, token: "" });
    if (r.method === "google.com") throw friendly("This email signs in with Google, so there's no password to reset. Please use Continue with Google.");
  } catch (e) {
    if (e.friendly) throw e;
    if (e.status === 429) throw friendly("Please wait a few minutes before asking for another email.");
    await sendPasswordResetEmail(auth, email, { url: `${window.location.origin}/login` });
  }
}

/** Opens Google sign-in. Uses a pop-up, or a full-page redirect if the browser blocks pop-ups (returns null then). */
export async function googleSignIn() {
  try {
    const cred = await signInWithPopup(auth, google);
    return { user: cred.user, isNew: Boolean(getAdditionalUserInfo(cred)?.isNewUser) };
  } catch (e) {
    if (e?.code === "auth/popup-blocked" || e?.code === "auth/operation-not-supported-in-this-environment") {
      await signInWithRedirect(auth, google);
      return null;
    }
    throw e;
  }
}

/** Result of a Google redirect sign-in, after the browser comes back to Spendly. */
export async function googleRedirectResult() {
  const cred = await getRedirectResult(auth);
  return cred ? { user: cred.user, isNew: Boolean(getAdditionalUserInfo(cred)?.isNewUser) } : null;
}

/** Undo a Google sign-in that Spendly refused (email already registered with a password). */
export async function discardGoogle(isNew) {
  if (isNew) await auth.currentUser?.delete().catch(() => {});
  await signOut(auth).catch(() => {});
}

export const firebaseSignOut = () => signOut(auth).catch(() => {});
