import { useState } from 'react';
import {
  ArrowLeft,
  Eye,
  EyeOff,
  Fingerprint,
  Info,
  Lock,
  ShieldCheck,
} from 'lucide-react';
import type {
  AppEntry,
  LauncherState,
  LockAccentPreset,
  LockBgStyle,
  LockBiometricLayout,
  LockKeypadStyle,
  PinLockConfig,
} from '../types/launcher';
import { hashPin } from '../utils/crypto';
import { AppIconBadge } from './AppIconGlyph';

interface HiddenVaultScreenProps {
  state: LauncherState;
  hiddenApps: AppEntry[];
  installedApps: AppEntry[];
  isDark: boolean;
  accentColor: string;
  onAccent: string;
  getAppLabel: (app: AppEntry) => string;
  onBack: () => void;
  onRelockNow: () => void;
  onLaunchHiddenApp: (app: AppEntry) => void;
  onToggleHidden: (appId: string) => void;
  onUpdateOs: (patch: Partial<LauncherState['os']>) => void;
  onUpdatePinLock: (pinLock: PinLockConfig) => void;
  onNotify: (message: string) => void;
}

export function HiddenVaultScreen({
  state,
  hiddenApps,
  installedApps,
  isDark,
  accentColor,
  onAccent,
  getAppLabel,
  onBack,
  onRelockNow,
  onLaunchHiddenApp,
  onToggleHidden,
  onUpdateOs,
  onUpdatePinLock,
  onNotify,
}: HiddenVaultScreenProps) {
  const [manageMode, setManageMode] = useState(false);
  const [styleOpen, setStyleOpen] = useState(false);
  const [pinDraft, setPinDraft] = useState('');
  const [settingPin, setSettingPin] = useState(false);
  const lockStyle = state.os.lockScreenStyle;
  const updateLockStyle = (patch: Partial<typeof lockStyle>) =>
    onUpdateOs({ lockScreenStyle: { ...lockStyle, ...patch } });

  const mutedText = isDark ? 'text-zinc-400' : 'text-zinc-500';
  const cardClass = `rounded-2xl border p-3.5 ${
    isDark ? 'border-zinc-800 bg-zinc-900/70' : 'border-zinc-200 bg-white'
  }`;

  const handleSetQuickPin = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!/^\d{4}$/.test(pinDraft)) return;
    setSettingPin(true);
    try {
      const record = await hashPin(pinDraft);
      onUpdatePinLock({
        enabled: true,
        saltHex: record.saltHex,
        hashHex: record.hashHex,
        biometricEnabled: state.pinLock.biometricEnabled,
        lockHiddenDrawer: true,
      });
      setPinDraft('');
      onNotify('Hidden Vault PIN saved (salted SHA-256 / Keystore)');
    } finally {
      setSettingPin(false);
    }
  };

  return (
    <div
      className="animate-sheet-in relative z-20 flex min-h-0 flex-1 flex-col"
      style={{
        backgroundColor:
          state.theme === 'amoled'
            ? '#000000'
            : isDark
            ? 'rgba(14,15,18,0.97)'
            : 'rgba(247,246,243,0.98)',
      }}
    >
      {/* Header */}
      <div className="flex shrink-0 items-center justify-between border-b border-zinc-200/80 px-4 pb-3 pt-2 dark:border-zinc-800/80">
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={onBack}
            aria-label="Exit Hidden Vault"
            className="flex h-8 w-8 items-center justify-center rounded-lg"
          >
            <ArrowLeft className="h-4 w-4" aria-hidden="true" />
          </button>
          <div>
            <h3 className="flex items-center gap-1.5 text-sm font-semibold">
              <ShieldCheck className="h-4 w-4" style={{ color: accentColor }} aria-hidden="true" />
              <span>Hidden apps vault</span>
            </h3>
            <p className={`text-[10px] ${mutedText}`}>
              {state.pinLock.enabled ? 'PIN / Biometric protected' : 'No PIN set yet'}
            </p>
          </div>
        </div>

        <div className="flex items-center gap-1">
          <button
            type="button"
            onClick={() => setStyleOpen((v) => !v)}
            className="rounded-lg border px-2 py-1 text-[10px] font-medium"
            style={
              styleOpen
                ? { borderColor: accentColor, color: accentColor }
                : { borderColor: isDark ? '#3f3f46' : '#d4d4d8' }
            }
          >
            PIN style
          </button>
          <button
            type="button"
            onClick={() => setManageMode((m) => !m)}
            className="rounded-lg border px-2 py-1 text-[10px] font-medium"
            style={
              manageMode
                ? { borderColor: accentColor, color: accentColor }
                : { borderColor: isDark ? '#3f3f46' : '#d4d4d8' }
            }
          >
            {manageMode ? 'Done' : 'Manage'}
          </button>
          {state.pinLock.enabled && (
            <button
              type="button"
              onClick={onRelockNow}
              className="rounded-lg border border-zinc-600/50 px-2 py-1 text-[10px] font-medium"
            >
              Lock
            </button>
          )}
        </div>
      </div>

      {/* Body */}
      <div className="thin-scroll flex-1 space-y-3.5 overflow-y-auto px-4 pb-6 pt-3.5 text-xs">
        {/* Custom Internal PIN Lock Page Styling */}
        {styleOpen && (
          <section className={`${cardClass} space-y-2.5`}>
            <div className="font-semibold">Internal PIN screen style</div>
            <p className={`text-[10px] leading-snug ${mutedText}`}>
              Styles GridLaunch&apos;s vault &amp; app lock only — never overrides Android&apos;s real Keyguard.
            </p>
            <div className="grid grid-cols-2 gap-2 text-[10px]">
              <label className="space-y-1">
                <span className={mutedText}>Background</span>
                <select
                  value={lockStyle.bgStyle}
                  onChange={(e) => updateLockStyle({ bgStyle: e.target.value as LockBgStyle })}
                  className={`h-7 w-full rounded-lg border px-1.5 ${
                    isDark ? 'border-zinc-700 bg-zinc-950 text-zinc-100' : 'border-zinc-300 bg-zinc-50 text-zinc-900'
                  }`}
                >
                  <option value="scrim">Solid scrim (low RAM)</option>
                  <option value="wallpaper">Lock wallpaper</option>
                  <option value="amoled">True AMOLED</option>
                  <option value="blur">Blurred wallpaper</option>
                </select>
              </label>
              <label className="space-y-1">
                <span className={mutedText}>Keypad</span>
                <select
                  value={lockStyle.keypadStyle}
                  onChange={(e) => updateLockStyle({ keypadStyle: e.target.value as LockKeypadStyle })}
                  className={`h-7 w-full rounded-lg border px-1.5 ${
                    isDark ? 'border-zinc-700 bg-zinc-950 text-zinc-100' : 'border-zinc-300 bg-zinc-50 text-zinc-900'
                  }`}
                >
                  <option value="circle">Circles</option>
                  <option value="grid">Grid tiles</option>
                  <option value="minimal">Minimal</option>
                </select>
              </label>
              <label className="space-y-1">
                <span className={mutedText}>Accent</span>
                <select
                  value={lockStyle.accentPreset}
                  onChange={(e) => updateLockStyle({ accentPreset: e.target.value as LockAccentPreset })}
                  className={`h-7 w-full rounded-lg border px-1.5 ${
                    isDark ? 'border-zinc-700 bg-zinc-950 text-zinc-100' : 'border-zinc-300 bg-zinc-50 text-zinc-900'
                  }`}
                >
                  <option value="auto">Theme auto</option>
                  <option value="emerald">Emerald</option>
                  <option value="amber">Amber</option>
                  <option value="slate">Slate</option>
                  <option value="rose">Rose</option>
                </select>
              </label>
              <label className="space-y-1">
                <span className={mutedText}>Biometric button</span>
                <select
                  value={lockStyle.biometricLayout}
                  onChange={(e) => updateLockStyle({ biometricLayout: e.target.value as LockBiometricLayout })}
                  className={`h-7 w-full rounded-lg border px-1.5 ${
                    isDark ? 'border-zinc-700 bg-zinc-950 text-zinc-100' : 'border-zinc-300 bg-zinc-50 text-zinc-900'
                  }`}
                >
                  <option value="inline">Keypad corner</option>
                  <option value="pill">Pill button</option>
                  <option value="hidden">Hidden</option>
                </select>
              </label>
            </div>
            <div className="flex items-center justify-between text-[11px]">
              <span>Show clock &amp; date header</span>
              <button
                type="button"
                onClick={() => updateLockStyle({ showClock: !lockStyle.showClock })}
                className="text-[10px] font-semibold"
                style={{ color: lockStyle.showClock ? accentColor : undefined }}
              >
                {lockStyle.showClock ? 'On' : 'Off'}
              </button>
            </div>
            <input
              type="text"
              maxLength={32}
              value={lockStyle.greetingText}
              onChange={(e) => updateLockStyle({ greetingText: e.target.value })}
              placeholder="Custom greeting header"
              className={`h-7 w-full rounded-lg border px-2 text-[11px] ${
                isDark ? 'border-zinc-700 bg-zinc-950 text-zinc-100' : 'border-zinc-300 bg-zinc-50 text-zinc-900'
              }`}
            />
          </section>
        )}

        {/* Quick PIN Setup Banner if not yet protected */}
        {!state.pinLock.enabled && (
          <form onSubmit={handleSetQuickPin} className={cardClass}>
            <div className="flex items-center gap-2 font-semibold">
              <Lock className="h-3.5 w-3.5" style={{ color: accentColor }} aria-hidden="true" />
              <span>Set vault PIN / password</span>
            </div>
            <p className={`mt-1 text-[10px] leading-relaxed ${mutedText}`}>
              Protect hidden apps with a salted SHA-256 PIN (Keystore-backed on Android) plus optional BiometricPrompt unlock.
            </p>
            <div className="mt-2.5 flex items-center gap-2">
              <input
                type="password"
                inputMode="numeric"
                maxLength={4}
                value={pinDraft}
                onChange={(e) => setPinDraft(e.target.value.replace(/\D/g, '').slice(0, 4))}
                placeholder="4-digit PIN"
                className={`h-8 flex-1 rounded-lg border px-2.5 font-mono text-xs tracking-[0.25em] ${
                  isDark ? 'border-zinc-700 bg-zinc-950 text-zinc-100' : 'border-zinc-300 bg-zinc-50 text-zinc-900'
                }`}
              />
              <button
                type="submit"
                disabled={pinDraft.length !== 4 || settingPin}
                className="h-8 rounded-lg px-3 text-[11px] font-medium disabled:opacity-40"
                style={{ backgroundColor: accentColor, color: onAccent }}
              >
                Save PIN
              </button>
            </div>
          </form>
        )}

        {/* Hidden Apps Grid (Launch & Use Directly) OR Manage Checklist */}
        {manageMode ? (
          <section className="space-y-2">
            <div className={`text-[11px] font-medium ${mutedText}`}>
              Toggle apps to hide from home, drawer, and search
            </div>
            <div
              className={`divide-y rounded-2xl border ${
                isDark ? 'divide-zinc-800 border-zinc-800 bg-zinc-900/50' : 'divide-zinc-200 border-zinc-200 bg-white'
              }`}
            >
              {installedApps.map((app) => {
                const isHidden = state.hiddenAppIds.includes(app.id);
                return (
                  <button
                    key={app.id}
                    type="button"
                    onClick={() => onToggleHidden(app.id)}
                    className="flex w-full items-center justify-between gap-2 px-3 py-2 text-left"
                  >
                    <div className="min-w-0">
                      <div className="truncate font-medium">{getAppLabel(app)}</div>
                      <div className="truncate font-mono text-[9px] opacity-55">{app.packageName}</div>
                    </div>
                    <span
                      className="inline-flex shrink-0 items-center gap-1 rounded-lg px-2 py-0.5 text-[10px] font-medium"
                      style={
                        isHidden
                          ? { backgroundColor: accentColor, color: onAccent }
                          : { backgroundColor: isDark ? 'rgba(255,255,255,0.07)' : 'rgba(24,24,27,0.06)' }
                      }
                    >
                      {isHidden ? <EyeOff className="h-3 w-3" aria-hidden="true" /> : <Eye className="h-3 w-3" aria-hidden="true" />}
                      <span>{isHidden ? 'Hidden' : 'Visible'}</span>
                    </span>
                  </button>
                );
              })}
            </div>
          </section>
        ) : (
          <section className="space-y-2.5">
            <div className="flex items-center justify-between text-[11px]">
              <span className={`font-medium ${mutedText}`}>
                Tap to launch while hidden ({hiddenApps.length})
              </span>
            </div>
            {hiddenApps.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-zinc-500/40 p-5 text-center text-xs text-zinc-500">
                No hidden apps yet. Tap <strong>Manage</strong> above to move installed apps into this vault.
              </div>
            ) : (
              <div className="grid grid-cols-3 gap-3 rounded-2xl border border-zinc-500/20 p-3">
                {hiddenApps.map((app) => (
                  <button
                    key={app.id}
                    type="button"
                    onClick={() => onLaunchHiddenApp(app)}
                    className="flex flex-col items-center gap-1.5 rounded-xl p-1.5 transition-colors hover:bg-white/5"
                  >
                    <AppIconBadge
                      app={app}
                      theme={state.theme}
                      shape={state.grid.iconShape}
                      iconPackId={state.os.iconPackId}
                      size="md"
                      materialYouAccent={accentColor}
                      materialYouEnabled={state.materialYouEnabled}
                      normalized={state.grid.iconNormalization}
                    />
                    <span className="max-w-[74px] truncate text-[11px] font-medium">
                      {getAppLabel(app)}
                    </span>
                  </button>
                ))}
              </div>
            )}
          </section>
        )}

        {/* Vault Security & Recents Controls */}
        <section className={`${cardClass} space-y-2.5`}>
          <div className="font-semibold">Vault privacy & Recents</div>
          <button
            type="button"
            onClick={() => onUpdateOs({ relockVaultOnExit: !state.os.relockVaultOnExit })}
            className="flex w-full items-center justify-between py-0.5 text-left"
          >
            <span className="text-[11px]">Re-lock vault on exit (Home / switch)</span>
            <span className="text-[10px] font-semibold" style={{ color: state.os.relockVaultOnExit ? accentColor : undefined }}>
              {state.os.relockVaultOnExit ? 'On' : 'Off'}
            </span>
          </button>
          <button
            type="button"
            onClick={() =>
              onUpdateOs({ hiddenVaultExcludeRecents: !state.os.hiddenVaultExcludeRecents })
            }
            className="flex w-full items-center justify-between py-0.5 text-left"
          >
            <span className="text-[11px]">Exclude from Recents launch flags</span>
            <span className="text-[10px] font-semibold" style={{ color: state.os.hiddenVaultExcludeRecents ? accentColor : undefined }}>
              {state.os.hiddenVaultExcludeRecents ? 'On' : 'Off'}
            </span>
          </button>
          {state.pinLock.enabled && (
            <button
              type="button"
              onClick={() =>
                onUpdatePinLock({
                  ...state.pinLock,
                  biometricEnabled: !state.pinLock.biometricEnabled,
                })
              }
              className="flex w-full items-center justify-between py-0.5 text-left"
            >
              <span className="inline-flex items-center gap-1.5 text-[11px]">
                <Fingerprint className="h-3.5 w-3.5" aria-hidden="true" />
                <span>BiometricPrompt unlock</span>
              </span>
              <span className="text-[10px] font-semibold" style={{ color: state.pinLock.biometricEnabled ? accentColor : undefined }}>
                {state.pinLock.biometricEnabled ? 'On' : 'Off'}
              </span>
            </button>
          )}
        </section>

        {/* Honest Android OS Platform Limitation Note */}
        <section
          className={`flex items-start gap-2 rounded-2xl border p-3 text-[10px] leading-relaxed ${
            isDark ? 'border-zinc-800 bg-zinc-900/40 text-zinc-400' : 'border-zinc-200 bg-zinc-50 text-zinc-600'
          }`}
        >
          <Info className="mt-0.5 h-3.5 w-3.5 shrink-0" style={{ color: accentColor }} aria-hidden="true" />
          <p>
            <strong>Android Recents note:</strong> GridLaunch launches hidden apps with{' '}
            <span className="font-mono">FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS</span> and{' '}
            <span className="font-mono">FLAG_ACTIVITY_NEW_TASK</span>. On standard non-rooted
            Android, a third-party launcher cannot forcibly remove another app&apos;s task card
            once the OS creates it; enable <strong>Re-lock vault on exit</strong> so hidden access
            locks immediately when returning home.
          </p>
        </section>
      </div>
    </div>
  );
}
