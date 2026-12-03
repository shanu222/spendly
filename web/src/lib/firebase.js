import { initializeApp } from "firebase/app";
import {
  GoogleAuthProvider, browserLocalPersistence, createUserWithEmailAndPassword, getAuth, getRedirectResult,
  sendEmailVerification, sendPasswordResetEmail, setPersistence, signInWithEmailAndPassword, signInWithPopup,
  signInWithRedirect, signOut, updateProfile,
} from "firebase/auth";

// Public web config (safe to ship in the browser). Can be overridden with VITE_FIREBASE_* variables.
const env = import.meta.env;
const config = {
  apiKey: env.VITE_FIREBASE_API_KEY || "AIzaSyCHcaJgbuCzCpoA4S4M4eWP4u_mL3V2aQQ",
  authDomain: env.VITE_FIREBASE_AUTH_DOMAIN || "spendly-c664c.firebaseapp.com",
  projectId: env.VITE_FIREBASE_PROJECT_ID || "spendly-c664c",
  storageBucket: env.VITE_FIREBASE_STORAGE_BUCKET || "spendly-c664c.firebasestorage.app",
  messagingSenderId: env.VITE_FIREBASE_MESSAGING_SENDER_ID || "1045396914153",
  appId: env.VITE_FIREBASE_APP_ID || "1:1045396914153:web:2fd398d45b2a25a2a15578",
};

const app = initializeApp(config);
export const auth = getAuth(app);
auth.useDeviceLanguage();
setPersistence(auth, browserLocalPersistence).catch(() => {});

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
    "auth/cancelled-popup-request": "",
    "auth/user-disabled": "This account has been suspended. Please contact support.",
    "auth/account-exists-with-different-credential": "This email is already registered with a different sign-in method.",
    "auth/requires-recent-login": "For your security, please sign in again and retry.",
  };
  if (code in map) return map[code];
  return err?.status ? err.message : "Something went wrong. Please try again.";
}

export async function emailSignUp(name, email, password) {
  const cred = await createUserWithEmailAndPassword(auth, email, password);
  if (name) await updateProfile(cred.user, { displayName: name });
  await sendEmailVerification(cred.user, verifyLink());
  return cred.user;
}

export const emailSignIn = async (email, password) => (await signInWithEmailAndPassword(auth, email, password)).user;
export const resendVerification = () => auth.currentUser && sendEmailVerification(auth.currentUser, verifyLink());
export const resetPassword = (email) => sendPasswordResetEmail(auth, email, { url: `${window.location.origin}/login` });

export async function googleSignIn() {
  try {
    return (await signInWithPopup(auth, google)).user;
  } catch (e) {
    // Some phone browsers block pop-ups; fall back to a full-page redirect.
    if (e?.code === "auth/popup-blocked" || e?.code === "auth/operation-not-supported-in-this-environment") {
      await signInWithRedirect(auth, google);
      return null;
    }
    throw e;
  }
}
export const googleRedirectResult = async () => (await getRedirectResult(auth))?.user || null;

export const firebaseSignOut = () => signOut(auth).catch(() => {});
