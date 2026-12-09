import { useEffect } from "react";
import { Link } from "react-router-dom";
import { Logo } from "../components/ui";

const UPDATED = "9 December 2026";
const CONTACT = "shahnawaz@sustainablesolution360.com";

function H({ children }) {
  return <h2 className="mt-10 text-xl font-bold text-ink">{children}</h2>;
}

export default function Terms() {
  useEffect(() => { window.scrollTo(0, 0); }, []);
  return (
    <div className="min-h-screen">
      <header className="border-b border-line bg-white">
        <div className="mx-auto flex max-w-3xl items-center justify-between px-5 py-4">
          <Link to="/"><Logo /></Link>
          <Link to="/login" className="text-sm font-semibold text-brand-700 hover:underline">Sign in</Link>
        </div>
      </header>
      <main className="mx-auto max-w-3xl px-5 py-10 text-[15px] leading-relaxed text-ink-2">
        <h1 className="text-3xl font-extrabold text-ink">Terms of service</h1>
        <p className="mt-2 text-sm text-ink-3">Last updated {UPDATED}</p>
        <p className="mt-6">
          These terms apply to the Spendly website and the Spendly Android app ("Spendly"), provided by Resilience Technologies Labs (SMC-Private) Limited,
          Islamabad, Pakistan ("we"). By creating an account or using Spendly you agree to them.
        </p>

        <H>What Spendly is</H>
        <p className="mt-3">
          Spendly is a tool for recording your own spending, setting budgets, tracking bills and savings goals, and seeing summaries of your money. It does not
          hold money, make payments, connect to your bank, lend money or provide banking services. Spendly is free to use. The Android app shows ads.
        </p>

        <H>Your account</H>
        <ul className="mt-3 list-disc space-y-2 pl-5">
          <li>You must be at least 13 years old to use Spendly.</li>
          <li>Give accurate sign-up details and keep your password private. You are responsible for activity on your account.</li>
          <li>One person, one account. Each email address can have one Spendly account, either with a password or with Google sign-in.</li>
        </ul>

        <H>Your data</H>
        <p className="mt-3">
          The expenses, receipts and other information you add belong to you. You give us permission to store and process them only to run Spendly for you,
          as described in our <Link to="/privacy" className="font-semibold text-brand-700 hover:underline">privacy policy</Link>. You can export your expenses
          or delete your account and data at any time.
        </p>

        <H>Receipt reading, insights and tips</H>
        <p className="mt-3">
          Spendly uses automated tools, including AI services, to read receipts and to write summaries and tips. They can make mistakes, so please check the
          details before saving. Figures such as "safe to spend" and forecasts are estimates based on what you have entered. Tips are general guidance, not
          financial, tax or legal advice. Decisions about your money remain yours.
        </p>

        <H>Fair use</H>
        <p className="mt-3">Please don't misuse Spendly. In particular, don't:</p>
        <ul className="mt-3 list-disc space-y-2 pl-5">
          <li>upload content you have no right to share, or anything unlawful or harmful;</li>
          <li>try to access other people's accounts or data, or interfere with the service or its security;</li>
          <li>use automated means to send large numbers of requests, or resell the service.</li>
        </ul>
        <p className="mt-3">We may suspend or close accounts that break these terms, and we'll tell you why where we can.</p>

        <H>Availability and changes</H>
        <p className="mt-3">
          We work to keep Spendly running and your data safe, but the service is provided "as is" and may sometimes be unavailable. We may change or improve
          features over time. If we make important changes to these terms, we'll update the date above and let you know in the app.
        </p>

        <H>Liability</H>
        <p className="mt-3">
          To the extent the law allows, we are not responsible for losses caused by relying on figures, estimates or tips shown in Spendly, or for indirect
          losses. Nothing in these terms limits rights you have under consumer protection laws that apply to you.
        </p>

        <H>Ending your use</H>
        <p className="mt-3">You can stop using Spendly at any time and delete your account from the app or website. Deleting your account permanently removes your data.</p>

        <H>Law and contact</H>
        <p className="mt-3">
          These terms are governed by the laws of Pakistan. Questions or complaints:{" "}
          <a className="font-semibold text-brand-700 hover:underline" href={`mailto:${CONTACT}`}>{CONTACT}</a>.
        </p>
      </main>
      <footer className="border-t border-line">
        <div className="mx-auto flex max-w-3xl flex-wrap gap-4 px-5 py-8 text-sm text-ink-3">
          <Link to="/privacy" className="hover:text-ink">Privacy</Link>
          <span>© {new Date().getFullYear()} Spendly by Resilience Technologies Labs</span>
        </div>
      </footer>
    </div>
  );
}
