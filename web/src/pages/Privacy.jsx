import { useEffect } from "react";
import { Link, useLocation } from "react-router-dom";
import { Logo } from "../components/ui";

const UPDATED = "9 December 2026 (ads in the Android app)";
const CONTACT = "shahnawaz@sustainablesolution360.com";

function H({ id, children }) {
  return <h2 id={id} className="mt-10 scroll-mt-20 text-xl font-bold">{children}</h2>;
}

export default function Privacy() {
  const { hash } = useLocation();
  useEffect(() => {
    if (hash) document.getElementById(hash.slice(1))?.scrollIntoView();
    else window.scrollTo(0, 0);
  }, [hash]);
  return (
    <div className="min-h-screen">
      <header className="border-b border-line bg-white">
        <div className="mx-auto flex max-w-3xl items-center justify-between px-5 py-4">
          <Link to="/"><Logo /></Link>
          <Link to="/login" className="text-sm font-semibold text-brand-700 hover:underline">Sign in</Link>
        </div>
      </header>
      <main className="mx-auto max-w-3xl px-5 py-10 text-[15px] leading-relaxed text-ink-2">
        <h1 className="text-3xl font-extrabold text-ink">Privacy policy</h1>
        <p className="mt-2 text-sm text-ink-3">Last updated {UPDATED}</p>
        <p className="mt-6">
          Spendly is an expense tracker made by Resilience Technologies Labs (SMC-Private) Limited, Islamabad, Pakistan. This policy covers the Spendly website and the
          Spendly Android app. It explains what we keep, why, and how you can remove it.
        </p>

        <H id="data">What we collect</H>
        <ul className="mt-3 list-disc space-y-2 pl-5">
          <li><b className="text-ink">Account details:</b> your name and email address. Sign-in is handled by Google Firebase Authentication, either with your email and a password or with your Google account. We never see your Google password.</li>
          <li><b className="text-ink">What you add:</b> expenses, categories, budgets, savings goals, bills, your currency and, if you choose to give it, your monthly income.</li>
          <li><b className="text-ink">Receipt images:</b> photos, screenshots or PDFs you upload so the details can be filled in for you.</li>
          <li><b className="text-ink">Basic usage records:</b> when you last used the app, and technical logs needed to keep the service running and secure.</li>
        </ul>
        <p className="mt-3">We don't collect your contacts, location, bank logins or card numbers, and Spendly does not connect to your bank.</p>

        <H id="use">How we use it</H>
        <ul className="mt-3 list-disc space-y-2 pl-5">
          <li>To show your spending, charts, budgets, bills and goals, and to work out what is safe to spend.</li>
          <li>To read receipts and to write the monthly summary and tips. For this, the receipt image or a summary of your figures is sent to an AI service (such as OpenAI, Google, Anthropic or Groq) to produce a result. These services process it on our behalf and are not allowed to use it for advertising.</li>
          <li>To send account emails, such as confirming your address or resetting your password.</li>
        </ul>
        <p className="mt-3">We don't sell your data, and we don't share your account or spending information with anyone for their own marketing.</p>

        <H id="ads">Ads in the Android app</H>
        <p className="mt-3">
          The free Android app shows a small number of ads from Google AdMob. To show and measure ads, Google may collect your device's advertising ID, rough location
          based on your IP address, and information about how ads are viewed and tapped. Your expenses, receipts, income and other figures are never shared with
          advertisers or used to choose ads. If you are in the European Economic Area, the UK or Switzerland, the app asks for your consent first, and you can change
          your choice any time under <b className="text-ink">You › Ad privacy choices</b>. You can also reset or delete your advertising ID in your phone's settings
          (Settings › Privacy › Ads). Google's use of this data is described at{" "}
          <a className="font-semibold text-brand-700 hover:underline" href="https://policies.google.com/technologies/partner-sites" target="_blank" rel="noreferrer">policies.google.com/technologies/partner-sites</a>.
          The website has no ads.
        </p>

        <H id="storage">Where it is stored</H>
        <p className="mt-3">
          Your account and expenses are stored in a database hosted by Railway. Receipt images are stored privately with Cloudflare R2 and can only be opened
          through short-lived signed links from your own account. Sign-in is provided by Google Firebase and account emails are sent through Resend. Data is sent
          over encrypted connections (HTTPS).
        </p>

        <H id="device">On your phone</H>
        <p className="mt-3">
          The Android app keeps your sign-in and a few settings (app lock, bill reminders, hide amounts) on your phone. It uses the camera or your photos only when
          you choose to add a receipt, and notifications only if you turn on bill reminders.
        </p>

        <H id="delete">Deleting your account and data</H>
        <p className="mt-3">You can delete your account at any time:</p>
        <ul className="mt-3 list-disc space-y-2 pl-5">
          <li>In the app: <b className="text-ink">You › Delete account</b>.</li>
          <li>On the website: <b className="text-ink">Settings › Your data › Delete account</b>.</li>
          <li>Or email <a className="font-semibold text-brand-700 hover:underline" href={`mailto:${CONTACT}?subject=Delete my Spendly account`}>{CONTACT}</a> from the address you signed up with, and we'll delete it within 7 days.</li>
        </ul>
        <p className="mt-3">
          Deleting your account permanently removes your profile, expenses, budgets, goals, bills and receipt images. Server logs are kept for up to 90 days and
          then removed. You can download all your expenses as a CSV file before you delete your account.
        </p>

        <H id="children">Children</H>
        <p className="mt-3">Spendly is not meant for children under 13, and we don't knowingly collect their information.</p>

        <H id="changes">Changes and contact</H>
        <p className="mt-3">
          If we change this policy we'll update the date above, and for important changes we'll tell you in the app. Questions or requests:{" "}
          <a className="font-semibold text-brand-700 hover:underline" href={`mailto:${CONTACT}`}>{CONTACT}</a>.
        </p>
      </main>
      <footer className="border-t border-line">
        <div className="mx-auto max-w-3xl px-5 py-8 text-sm text-ink-3">© {new Date().getFullYear()} Spendly by Resilience Technologies Labs</div>
      </footer>
    </div>
  );
}
