import { ArrowLeft, CheckCircle2, Loader2, MailCheck, PieChart, PiggyBank, ScanLine } from "lucide-react";
import { useEffect, useState } from "react";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { Field, Logo } from "../components/ui";
import { api } from "../lib/api";
import { auth, authMessage, discardGoogle, googleRedirectResult, emailSignIn, emailSignUp, firebaseSignOut, googleSignIn, resendVerification, resetPassword } from "../lib/firebase";
import { useSession } from "../lib/session";

function GoogleMark() {
  return (
    <svg width="18" height="18" viewBox="0 0 48 48" aria-hidden="true">
      <path fill="#FFC107" d="M43.6 20.5H42V20H24v8h11.3C33.7 32.7 29.2 36 24 36c-6.6 0-12-5.4-12-12s5.4-12 12-12c3.1 0 5.8 1.2 7.9 3.1l5.7-5.7C34 6.1 29.3 4 24 4 12.9 4 4 12.9 4 24s8.9 20 20 20 20-8.9 20-20c0-1.3-.1-2.4-.4-3.5z" />
      <path fill="#FF3D00" d="M6.3 14.7l6.6 4.8C14.7 15.1 19 12 24 12c3.1 0 5.8 1.2 7.9 3.1l5.7-5.7C34 6.1 29.3 4 24 4 16.3 4 9.7 8.3 6.3 14.7z" />
      <path fill="#4CAF50" d="M24 44c5.2 0 9.9-2 13.4-5.2l-6.2-5.2C29.2 35.1 26.7 36 24 36c-5.2 0-9.6-3.3-11.3-7.9l-6.5 5C9.5 39.6 16.2 44 24 44z" />
      <path fill="#1976D2" d="M43.6 20.5H42V20H24v8h11.3c-.8 2.2-2.2 4.2-4.1 5.6l6.2 5.2C37 39.2 44 34 44 24c0-1.3-.1-2.4-.4-3.5z" />
    </svg>
  );
}

export default function Auth({ mode }) {
  const signup = mode === "signup";
  const { signIn } = useSession();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const [f, setF] = useState({ name: "", email: "", password: "" });
  const [busy, setBusy] = useState("");
  const [err, setErr] = useState("");
  const [note, setNote] = useState(params.get("verified") ? "Your email is confirmed. Sign in to continue." : "");
  const [view, setView] = useState("form"); // form | verify | reset | reset-sent

  useEffect(() => { setErr(""); setView("form"); }, [mode]);
  // Why the last session ended (expired, suspended or removed account).
  useEffect(() => {
    try {
      const n = sessionStorage.getItem("spendly-notice");
      if (n) { setErr(n); sessionStorage.removeItem("spendly-notice"); }
    } catch { /* ignore */ }
  }, []);

  async function finish(user, name) {
    const idToken = await user.getIdToken(true);
    const r = await api("/auth/firebase", { method: "POST", body: { idToken, name }, token: "" });
    await signIn(r.token, r.user);
    navigate(r.user.onboarded ? "/app" : "/welcome", { replace: true });
  }

  async function run(kind, fn) {
    setBusy(kind);
    setErr("");
    setNote("");
    try {
      await fn();
    } catch (e) {
      const m = authMessage(e);
      if (m) setErr(m);
    } finally {
      setBusy("");
    }
  }

  const submit = (e) => {
    e.preventDefault();
    run("email", async () => {
      if (signup) {
        await emailSignUp(f.name.trim(), f.email.trim(), f.password);
        setView("verify");
        return;
      }
      const user = await emailSignIn(f.email.trim(), f.password);
      if (!user.emailVerified) {
        await resendVerification(user.displayName || "").catch(() => {});
        setView("verify");
        return;
      }
      await finish(user);
    });
  };

  async function finishGoogle(result) {
    if (!result) return;
    try {
      await finish(result.user);
    } catch (e) {
      await discardGoogle(result.isNew && e.status === 409);
      throw e;
    }
  }
  const google = () => run("google", async () => finishGoogle(await googleSignIn()));

  // Coming back from a Google redirect (used when the browser blocks the pop-up).
  useEffect(() => {
    googleRedirectResult()
      .then((r) => { if (r) { setBusy("google"); return finishGoogle(r); } })
      .catch((e) => { const m = authMessage(e); if (m) setErr(m); })
      .finally(() => setBusy(""));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const checkVerified = () => run("check", async () => {
    await auth.currentUser?.reload();
    const user = auth.currentUser;
    if (!user) { setView("form"); return; }
    if (!user.emailVerified) { setErr("We haven't seen the confirmation yet. Open the link in the email, then try again."); return; }
    await finish(user, f.name.trim());
  });

  const resend = () => run("resend", async () => {
    await resendVerification(f.name.trim());
    setNote("We've sent a new link. It can take a minute to arrive.");
  });

  const sendReset = (e) => {
    e.preventDefault();
    run("reset", async () => {
      await resetPassword(f.email.trim());
      setView("reset-sent");
    });
  };

  const back = () => { firebaseSignOut(); setView("form"); setErr(""); setNote(""); };

  let body;
  if (view === "verify") {
    body = (
      <div>
        <span className="grid h-14 w-14 place-items-center rounded-2xl bg-brand-50 text-brand-700"><MailCheck size={28} /></span>
        <h1 className="mt-6 text-3xl font-extrabold">Check your email</h1>
        <p className="mt-3 leading-relaxed text-ink-2">We've sent a confirmation link to <b className="text-ink">{f.email || auth.currentUser?.email}</b>. Open it to activate your account, then come back here.</p>
        <p className="mt-2 text-sm text-ink-3">Can't find it? Check your Spam or Promotions folder.</p>
        {err && <p className="mt-5 rounded-xl bg-rose-50 px-3 py-2 text-sm text-rose-700" role="alert">{err}</p>}
        {note && <p className="mt-5 rounded-xl bg-brand-50 px-3 py-2 text-sm text-brand-800">{note}</p>}
        <button type="button" className="btn-primary mt-6 h-12 w-full text-[15px]" onClick={checkVerified} disabled={!!busy}>{busy === "check" && <Loader2 size={18} className="animate-spin" />} I've confirmed my email</button>
        <div className="mt-4 flex items-center justify-between text-sm">
          <button type="button" className="font-semibold text-brand-700 hover:underline disabled:opacity-50" onClick={resend} disabled={!!busy}>Send the link again</button>
          <button type="button" className="text-ink-3 hover:text-ink" onClick={back}>Use another email</button>
        </div>
      </div>
    );
  } else if (view === "reset" || view === "reset-sent") {
    body = (
      <div>
        <button type="button" onClick={back} className="mb-6 inline-flex items-center gap-1.5 text-sm font-medium text-ink-3 hover:text-ink"><ArrowLeft size={16} /> Back to sign in</button>
        <h1 className="text-3xl font-extrabold">Reset your password</h1>
        {view === "reset-sent" ? (
          <p className="mt-4 flex gap-2 rounded-xl bg-brand-50 p-4 text-[15px] text-brand-900"><CheckCircle2 size={20} className="mt-0.5 shrink-0 text-brand-600" /> If an account exists for {f.email}, you'll get an email with a link to choose a new password.</p>
        ) : (
          <form onSubmit={sendReset} className="mt-6 space-y-4">
            <p className="text-ink-3">Enter the email you signed up with and we'll send you a reset link.</p>
            <Field label="Email"><input type="email" className="input" autoComplete="email" value={f.email} onChange={(e) => setF({ ...f, email: e.target.value })} required /></Field>
            {err && <p className="rounded-xl bg-rose-50 px-3 py-2 text-sm text-rose-700" role="alert">{err}</p>}
            <button type="submit" className="btn-primary h-12 w-full text-[15px]" disabled={!!busy}>{busy && <Loader2 size={18} className="animate-spin" />} Send reset link</button>
          </form>
        )}
      </div>
    );
  } else {
    body = (
      <div>
        <h1 className="text-3xl font-extrabold">{signup ? "Create your account" : "Welcome back"}</h1>
        <p className="mt-2 text-ink-3">{signup ? "Free to start. No card needed." : "Sign in to see where your money went."}</p>
        {note && <p className="mt-5 flex items-center gap-2 rounded-xl bg-brand-50 px-3 py-2 text-sm text-brand-800"><CheckCircle2 size={16} /> {note}</p>}
        <button type="button" onClick={google} disabled={!!busy} className="mt-7 flex h-12 w-full items-center justify-center gap-3 rounded-xl border border-line bg-white text-[15px] font-semibold text-ink shadow-sm transition hover:bg-paper disabled:opacity-60">
          {busy === "google" ? <Loader2 size={18} className="animate-spin" /> : <GoogleMark />} Continue with Google
        </button>
        <div className="my-6 flex items-center gap-3 text-xs text-ink-3"><span className="h-px flex-1 bg-line" />or with email<span className="h-px flex-1 bg-line" /></div>
        <form onSubmit={submit} className="space-y-4">
          {signup && <Field label="Your name"><input className="input" autoComplete="name" value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} required /></Field>}
          <Field label="Email"><input type="email" className="input" autoComplete="email" value={f.email} onChange={(e) => setF({ ...f, email: e.target.value })} required /></Field>
          <Field label="Password" hint={signup ? "At least 8 characters" : undefined}>
            <input type="password" className="input" autoComplete={signup ? "new-password" : "current-password"} minLength={signup ? 8 : undefined} value={f.password} onChange={(e) => setF({ ...f, password: e.target.value })} required />
          </Field>
          {!signup && <div className="-mt-1 text-right"><button type="button" className="text-sm font-medium text-brand-700 hover:underline" onClick={() => { setErr(""); setView("reset"); }}>Forgot password?</button></div>}
          {err && <p className="rounded-xl bg-rose-50 px-3 py-2 text-sm text-rose-700" role="alert">{err}</p>}
          <button type="submit" className="btn-primary h-12 w-full text-[15px]" disabled={!!busy}>{busy === "email" && <Loader2 size={18} className="animate-spin" />}{signup ? "Create account" : "Sign in"}</button>
        </form>
        {signup && <p className="mt-4 text-center text-xs text-ink-3">We'll email you a link to confirm your address.</p>}
        <p className="mt-6 text-center text-sm text-ink-3">
          {signup ? "Already have an account? " : "New to Spendly? "}
          <Link to={signup ? "/login" : "/signup"} className="font-semibold text-brand-700 hover:underline">{signup ? "Sign in" : "Create an account"}</Link>
        </p>
      </div>
    );
  }

  return (
    <div className="grid min-h-screen lg:grid-cols-2">
      <div className="flex flex-col px-6 py-8 sm:px-12">
        <Link to="/"><Logo /></Link>
        <div className="mx-auto flex w-full max-w-sm flex-1 flex-col justify-center py-10">{body}</div>
      </div>
      <div className="relative hidden overflow-hidden bg-brand-900 lg:block">
        <div className="absolute -right-24 -top-24 h-96 w-96 rounded-full bg-brand-800" />
        <div className="absolute -bottom-32 -left-16 h-96 w-96 rounded-full bg-brand-800/60" />
        <div className="relative flex h-full flex-col justify-center p-14 text-white">
          <p className="text-sm font-semibold text-brand-200">With Spendly you can</p>
          <ul className="mt-6 space-y-5">
            {[
              [ScanLine, "Scan a receipt or payment screenshot", "Amount, shop, date and category are filled in for you."],
              [PieChart, "See where your money goes", "Clear charts by category, day and month."],
              [PiggyBank, "Find realistic ways to save", "Tips based on your own spending, not generic advice."],
            ].map(([Icon, t, d]) => (
              <li key={t} className="flex gap-4">
                <span className="grid h-11 w-11 shrink-0 place-items-center rounded-xl bg-white/10"><Icon size={21} className="text-brand-400" /></span>
                <span><span className="block text-lg font-semibold">{t}</span><span className="block text-white/70">{d}</span></span>
              </li>
            ))}
          </ul>
        </div>
      </div>
    </div>
  );
}
