import { Check, Shield, X } from 'lucide-react';

interface AboutPanelProps {
  onOpenKotlin: () => void;
  onOpenSecurity: () => void;
  accentColor: string;
  onAccent: string;
}

const INCLUDED = [
  'AppWidgetHost / AppWidgetHostView third-party widgets with resizing and stacked layers',
  'Built-in glance panels: clock/weather (if configured), calendar agenda, and offline media',
  'Double-tap lock/sleep via AccessibilityService with explicit in-app disclosure',
  'Optional NotificationListenerService unread badges with Android 15+ OTP redaction',
  'Toggleable left-screen RSS feed or smart suggestions, hotkeys, and swipe actions',
  'Local daily app timers, Deep Work / Evening focus modes, and minimalist text-only mode',
  'Third-party icon pack compatibility, 5 adaptive shapes, and per-app overrides',
  'Schema v2 JSON backup/restore (with explicit third-party widget re-bind note)',
  'R8/ProGuard rules, env-var release signing, and ~54.8 MB real asset manifest (zero padding)',
];

const EXCLUDED = [
  'No dummy or corrupt padding bytes in APK packaging',
  'No hardcoded signing passwords or API keys in source',
  'No ads, trackers, telemetry, or forced account login',
  'No AccessibilityService screen reading or keystroke capture',
  'No legacy DeviceAdmin lock/PIN quirks',
  'No third-party trademarks, OEM clones, or copyrighted media',
];

export function AboutPanel({ onOpenKotlin, onOpenSecurity, accentColor, onAccent }: AboutPanelProps) {
  return (
    <div className="mx-auto max-w-4xl space-y-10">
      <section className="space-y-4">
        <div className="text-xs text-zinc-500 dark:text-zinc-400">
          Teelee Interactives · Phase 2 · Version 2.0.0-phase2
        </div>
        <h1 className="font-display text-[clamp(2rem,3.4vw,3rem)] font-semibold leading-tight tracking-tight text-zinc-900 text-balance dark:text-zinc-50">
          GridLaunch is a clean, offline-first Android home screen built for speed and privacy.
        </h1>
        <p className="max-w-2xl text-base leading-relaxed text-zinc-600 dark:text-zinc-400">
          Designed as a lean Kotlin + MVVM skeleton with minimal RAM and battery overhead, zero
          logins, zero ads, and full state recovery across rotation and process death.
        </p>
        <div className="flex flex-wrap gap-3 pt-2">
          <button
            type="button"
            onClick={onOpenKotlin}
            className="h-10 rounded-xl px-5 text-xs font-medium transition-opacity hover:opacity-90"
            style={{ backgroundColor: accentColor, color: onAccent }}
          >
            Inspect Kotlin source
          </button>
          <button
            type="button"
            onClick={onOpenSecurity}
            className="h-10 rounded-xl border border-zinc-300 px-5 text-xs font-medium text-zinc-800 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-200 dark:hover:bg-zinc-800"
          >
            Backup & lock settings
          </button>
        </div>
      </section>

      {/* Local-Only Privacy Notice */}
      <section className="rounded-2xl border border-zinc-200 bg-white p-6 dark:border-zinc-800 dark:bg-zinc-950/60">
        <div className="flex items-start gap-3">
          <Shield className="mt-0.5 h-5 w-5 shrink-0 text-zinc-700 dark:text-zinc-300" aria-hidden="true" />
          <div className="space-y-2">
            <h2 className="font-display text-lg font-semibold text-zinc-900 dark:text-zinc-100">
              Local-only privacy notice
            </h2>
            <p className="text-sm leading-relaxed text-zinc-600 dark:text-zinc-400">
              GridLaunch operates strictly on your device. No account is required, no telemetry is
              transmitted, and no ad networks or tracking libraries are bundled. Layout backups
              export directly to a local JSON file you control. PIN verification uses salted
              SHA-256 hashing backed by Android Keystore in the native build (and Web Crypto in this
              preview), never storing plaintext credentials. Contacts are never read unless you
              explicitly grant permission inside Universal Search.
            </p>
          </div>
        </div>
      </section>

      {/* Scope Comparison */}
      <section className="grid gap-6 md:grid-cols-2">
        <div className="rounded-2xl border border-zinc-200 bg-white p-6 dark:border-zinc-800 dark:bg-zinc-950/60">
          <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
            Included in Phase 1
          </h3>
          <ul className="mt-4 space-y-2.5 text-sm text-zinc-700 dark:text-zinc-300">
            {INCLUDED.map((item) => (
              <li key={item} className="flex items-start gap-2.5">
                <Check className="mt-0.5 h-4 w-4 shrink-0 text-zinc-500 dark:text-zinc-400" aria-hidden="true" />
                <span>{item}</span>
              </li>
            ))}
          </ul>
        </div>

        <div className="rounded-2xl border border-zinc-200 bg-white p-6 dark:border-zinc-800 dark:bg-zinc-950/60">
          <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
            Strictly excluded
          </h3>
          <ul className="mt-4 space-y-2.5 text-sm text-zinc-700 dark:text-zinc-300">
            {EXCLUDED.map((item) => (
              <li key={item} className="flex items-start gap-2.5">
                <X className="mt-0.5 h-4 w-4 shrink-0 text-zinc-400" aria-hidden="true" />
                <span>{item}</span>
              </li>
            ))}
          </ul>
          <div className="mt-6 border-t border-zinc-200 pt-4 text-xs leading-relaxed text-zinc-500 dark:border-zinc-800 dark:text-zinc-400">
            Original skeleton created for <span className="font-medium text-zinc-900 dark:text-zinc-100">Teelee Interactives</span>. All app names, sample files, and wallpapers in this interactive preview are original and free of third-party trademarks.
          </div>
        </div>
      </section>
    </div>
  );
}
