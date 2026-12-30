import { useRef, useState } from 'react';
import {
  Check,
  Copy,
  Download,
  EyeOff,
  Fingerprint,
  KeyRound,
  Lock,
  RefreshCw,
  Shield,
  Upload,
} from 'lucide-react';
import type { LauncherState, WallpaperPreset } from '../types/launcher';
import { APP_CATALOG } from '../data/catalog';
import { hashPin } from '../utils/crypto';
import { buildBackupPayload, validateAndApplyBackup } from '../utils/storage';

interface LockBackupPanelProps {
  state: LauncherState;
  activeWallpaper: WallpaperPreset;
  onUpdatePinLock: (nextPinLock: LauncherState['pinLock']) => void;
  onToggleLockedApp: (appId: string) => void;
  onToggleHiddenApp: (appId: string) => void;
  onToggleBloatwareApp: (appId: string) => void;
  onToggleContactsPermission: () => void;
  onToggleNotificationPermission: () => void;
  onRequestAccessibilityEnable: () => void;
  onDisableAccessibility: () => void;
  onApplyBackupState: (nextState: LauncherState, summary: string) => void;
  onExportJson: () => void;
  onSimulateProcessDeath: () => void;
  onNotify: (message: string) => void;
}

export function LockBackupPanel({
  state,
  activeWallpaper,
  onUpdatePinLock,
  onToggleLockedApp,
  onToggleHiddenApp,
  onToggleBloatwareApp,
  onToggleContactsPermission,
  onToggleNotificationPermission,
  onRequestAccessibilityEnable,
  onDisableAccessibility,
  onApplyBackupState,
  onExportJson,
  onSimulateProcessDeath,
  onNotify,
}: LockBackupPanelProps) {
  const [newPin, setNewPin] = useState('');
  const [confirmPin, setConfirmPin] = useState('');
  const [pinMessage, setPinMessage] = useState<{ kind: 'ok' | 'err'; text: string } | null>(null);
  const [importText, setImportText] = useState('');
  const [importStatus, setImportStatus] = useState<{ kind: 'ok' | 'err'; text: string } | null>(null);
  const [copiedJson, setCopiedJson] = useState(false);
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  const isDark = state.theme === 'dark' || state.theme === 'amoled';
  const accent = state.materialYouEnabled
    ? isDark
      ? activeWallpaper.palette.accentDark
      : activeWallpaper.palette.accentLight
    : isDark
    ? '#a1b4c4'
    : '#374151';
  const onAccent = state.materialYouEnabled
    ? isDark
      ? activeWallpaper.palette.onAccentDark
      : activeWallpaper.palette.onAccentLight
    : isDark
    ? '#111827'
    : '#ffffff';

  const handleSavePin = async (e: React.FormEvent) => {
    e.preventDefault();
    if (newPin.length !== 4) {
      setPinMessage({ kind: 'err', text: 'PIN must be exactly 4 digits.' });
      return;
    }
    if (newPin !== confirmPin) {
      setPinMessage({ kind: 'err', text: 'PIN entries do not match.' });
      return;
    }
    const { saltHex, hashHex } = await hashPin(newPin);
    onUpdatePinLock({
      ...state.pinLock,
      enabled: true,
      saltHex,
      hashHex,
    });
    setNewPin('');
    setConfirmPin('');
    setPinMessage({ kind: 'ok', text: 'Salted SHA-256 PIN saved locally. Plaintext is discarded.' });
    onNotify('App & hidden-drawer lock enabled');
  };

  const handleDisablePin = () => {
    onUpdatePinLock({
      enabled: false,
      saltHex: '',
      hashHex: '',
      biometricEnabled: state.pinLock.biometricEnabled,
      lockHiddenDrawer: state.pinLock.lockHiddenDrawer,
    });
    setPinMessage({ kind: 'ok', text: 'PIN lock cleared.' });
    onNotify('PIN lock disabled');
  };

  const handleCopyBackup = () => {
    const json = JSON.stringify(buildBackupPayload(state), null, 2);
    navigator.clipboard?.writeText(json);
    setCopiedJson(true);
    onNotify('Backup JSON copied to clipboard');
    window.setTimeout(() => setCopiedJson(false), 1400);
  };

  const handleRestoreFromString = (raw: string) => {
    const result = validateAndApplyBackup(raw, state);
    if (result.ok) {
      onApplyBackupState(result.nextState, result.summary);
      setImportStatus({ kind: 'ok', text: result.summary });
      setImportText('');
    } else {
      setImportStatus({ kind: 'err', text: result.error });
    }
  };

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      const text = typeof reader.result === 'string' ? reader.result : '';
      handleRestoreFromString(text);
    };
    reader.readAsText(file);
    e.target.value = '';
  };

  const manageableApps = APP_CATALOG.filter((a) =>
    ['vault', 'ledger', 'notes', 'files', 'messages', 'carrier-hub', 'promo-store', 'tips-feed'].includes(a.id)
  );

  return (
    <div className="space-y-6">
      {/* PIN & Biometric Lock */}
      <section className="rounded-2xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950/60">
        <div className="flex items-start justify-between gap-4">
          <div>
            <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
              PIN and biometric lock
            </h3>
            <p className="mt-1 text-xs leading-relaxed text-zinc-600 dark:text-zinc-400">
              Protects selected apps and the hidden drawer. Backed by{' '}
              <span className="font-mono">AndroidKeyStore</span> and{' '}
              <span className="font-mono">BiometricPrompt</span> in Kotlin.
            </p>
          </div>
          <KeyRound className="h-4 w-4 shrink-0 text-zinc-400" aria-hidden="true" />
        </div>

        <form onSubmit={handleSavePin} className="mt-4 grid gap-3 sm:grid-cols-2">
          <div>
            <label className="mb-1 block text-[11px] font-medium text-zinc-600 dark:text-zinc-400">
              {state.pinLock.enabled ? 'New 4-digit PIN' : 'Set 4-digit PIN'}
            </label>
            <input
              type="password"
              inputMode="numeric"
              maxLength={4}
              value={newPin}
              onChange={(e) => setNewPin(e.target.value.replace(/\D/g, '').slice(0, 4))}
              placeholder="••••"
              className="h-10 w-full rounded-xl border border-zinc-300 bg-zinc-50 px-3 font-mono text-sm tracking-[0.3em] text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100"
            />
          </div>
          <div>
            <label className="mb-1 block text-[11px] font-medium text-zinc-600 dark:text-zinc-400">
              Confirm PIN
            </label>
            <input
              type="password"
              inputMode="numeric"
              maxLength={4}
              value={confirmPin}
              onChange={(e) => setConfirmPin(e.target.value.replace(/\D/g, '').slice(0, 4))}
              placeholder="••••"
              className="h-10 w-full rounded-xl border border-zinc-300 bg-zinc-50 px-3 font-mono text-sm tracking-[0.3em] text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100"
            />
          </div>
          <div className="flex flex-wrap gap-2 sm:col-span-2">
            <button
              type="submit"
              className="h-9 rounded-xl px-4 text-xs font-medium transition-opacity hover:opacity-90"
              style={{ backgroundColor: accent, color: onAccent }}
            >
              {state.pinLock.enabled ? 'Update PIN' : 'Enable lock'}
            </button>
            {state.pinLock.enabled && (
              <button
                type="button"
                onClick={handleDisablePin}
                className="h-9 rounded-xl border border-zinc-300 px-4 text-xs font-medium text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
              >
                Clear PIN
              </button>
            )}
          </div>
        </form>

        {pinMessage && (
          <p
            className={`mt-3 text-xs ${
              pinMessage.kind === 'ok' ? 'text-emerald-600 dark:text-emerald-400' : 'text-red-500'
            }`}
          >
            {pinMessage.text}
          </p>
        )}

        <div className="mt-4 space-y-2.5 border-t border-zinc-200 pt-4 text-xs dark:border-zinc-800">
          <button
            type="button"
            onClick={() =>
              onUpdatePinLock({ ...state.pinLock, biometricEnabled: !state.pinLock.biometricEnabled })
            }
            className="flex w-full items-center justify-between"
          >
            <span className="flex items-center gap-2 text-zinc-700 dark:text-zinc-300">
              <Fingerprint className="h-4 w-4 text-zinc-400" aria-hidden="true" />
              <span>Allow BiometricPrompt unlock</span>
            </span>
            <span className="font-medium text-zinc-900 dark:text-zinc-100">
              {state.pinLock.biometricEnabled ? 'On' : 'Off'}
            </span>
          </button>
          <button
            type="button"
            onClick={() =>
              onUpdatePinLock({ ...state.pinLock, lockHiddenDrawer: !state.pinLock.lockHiddenDrawer })
            }
            className="flex w-full items-center justify-between"
          >
            <span className="flex items-center gap-2 text-zinc-700 dark:text-zinc-300">
              <Shield className="h-4 w-4 text-zinc-400" aria-hidden="true" />
              <span>Require lock for hidden drawer</span>
            </span>
            <span className="font-medium text-zinc-900 dark:text-zinc-100">
              {state.pinLock.lockHiddenDrawer ? 'On' : 'Off'}
            </span>
          </button>
        </div>
      </section>

      {/* Transparent Permissions Audit */}
      <section className="rounded-2xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950/60">
        <div className="flex items-start justify-between gap-3">
          <div>
            <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
              Transparent permissions
            </h3>
            <p className="mt-1 text-xs text-zinc-600 dark:text-zinc-400">
              Every permission has one clear purpose and stays local on your device. No data brokerage.
            </p>
          </div>
          <Shield className="h-4 w-4 shrink-0 text-zinc-400" aria-hidden="true" />
        </div>

        <div className="mt-4 divide-y divide-zinc-200 text-xs dark:divide-zinc-800">
          <div className="flex items-start justify-between gap-3 py-2.5">
            <div>
              <div className="font-medium text-zinc-900 dark:text-zinc-100">
                QUERY_ALL_PACKAGES
              </div>
              <div className="text-[11px] text-zinc-500">
                Required strictly to list installed apps in your drawer and universal search.
              </div>
            </div>
            <span className="shrink-0 font-medium text-zinc-500">Core</span>
          </div>

          <div className="flex items-start justify-between gap-3 py-2.5">
            <div>
              <div className="font-medium text-zinc-900 dark:text-zinc-100">
                READ_CONTACTS (optional)
              </div>
              <div className="text-[11px] text-zinc-500">
                Disabled by default. Read only while searching inside Universal Search.
              </div>
            </div>
            <button
              type="button"
              onClick={onToggleContactsPermission}
              className="shrink-0 rounded-lg border border-zinc-300 px-2.5 py-1 text-[11px] font-medium dark:border-zinc-700"
            >
              {state.contactsPermissionGranted ? 'Revoke' : 'Grant'}
            </button>
          </div>

          <div className="flex items-start justify-between gap-3 py-2.5">
            <div>
              <div className="font-medium text-zinc-900 dark:text-zinc-100">
                AccessibilityService (optional)
              </div>
              <div className="text-[11px] text-zinc-500">
                Used only for double-tap Lock Screen action. Never reads text or keystrokes.
              </div>
            </div>
            <button
              type="button"
              onClick={() =>
                state.os.accessibilityLockEnabled
                  ? onDisableAccessibility()
                  : onRequestAccessibilityEnable()
              }
              className="shrink-0 rounded-lg border border-zinc-300 px-2.5 py-1 text-[11px] font-medium dark:border-zinc-700"
            >
              {state.os.accessibilityLockEnabled ? 'Revoke' : 'Enable'}
            </button>
          </div>

          <div className="flex items-start justify-between gap-3 py-2.5">
            <div>
              <div className="font-medium text-zinc-900 dark:text-zinc-100">
                NotificationListenerService (optional)
              </div>
              <div className="text-[11px] text-zinc-500">
                Shows unread badge counts and inline quick replies. Redacts OTP codes on Android 15+.
              </div>
            </div>
            <button
              type="button"
              onClick={onToggleNotificationPermission}
              className="shrink-0 rounded-lg border border-zinc-300 px-2.5 py-1 text-[11px] font-medium dark:border-zinc-700"
            >
              {state.os.notificationListenerEnabled ? 'Revoke' : 'Enable'}
            </button>
          </div>
        </div>
      </section>

      {/* Per-App Lock / Hidden / Bloatware Matrix */}
      <section className="rounded-2xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950/60">
        <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
          Privacy & bloatware overrides
        </h3>
        <p className="mt-1 text-xs text-zinc-600 dark:text-zinc-400">
          Toggle app lock, hidden drawer placement, or bloatware suppression for quick testing.
        </p>

        <div className="mt-4 divide-y divide-zinc-200 dark:divide-zinc-800">
          {manageableApps.map((app) => {
            const locked = state.lockedAppIds.includes(app.id);
            const hidden = state.hiddenAppIds.includes(app.id);
            const bloat = state.bloatwareAppIds.includes(app.id);
            return (
              <div key={app.id} className="flex flex-wrap items-center justify-between gap-2 py-2.5">
                <div className="min-w-0">
                  <div className="truncate text-xs font-medium text-zinc-900 dark:text-zinc-100">
                    {state.labelOverrides[app.id] || app.label}
                  </div>
                  <div className="truncate font-mono text-[10px] text-zinc-500">
                    {app.packageName}
                  </div>
                </div>
                <div className="flex items-center gap-1.5">
                  <button
                    type="button"
                    onClick={() => onToggleLockedApp(app.id)}
                    className={`flex items-center gap-1 rounded-lg border px-2 py-1 text-[11px] font-medium transition-colors ${
                      locked
                        ? 'border-zinc-900 bg-zinc-900 text-white dark:border-zinc-100 dark:bg-zinc-100 dark:text-zinc-900'
                        : 'border-zinc-300 text-zinc-600 dark:border-zinc-700 dark:text-zinc-400'
                    }`}
                  >
                    <Lock className="h-3 w-3" aria-hidden="true" />
                    <span>Lock</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => onToggleHiddenApp(app.id)}
                    className={`flex items-center gap-1 rounded-lg border px-2 py-1 text-[11px] font-medium transition-colors ${
                      hidden
                        ? 'border-zinc-900 bg-zinc-900 text-white dark:border-zinc-100 dark:bg-zinc-100 dark:text-zinc-900'
                        : 'border-zinc-300 text-zinc-600 dark:border-zinc-700 dark:text-zinc-400'
                    }`}
                  >
                    <EyeOff className="h-3 w-3" aria-hidden="true" />
                    <span>Hide</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => onToggleBloatwareApp(app.id)}
                    className={`rounded-lg border px-2 py-1 text-[11px] font-medium transition-colors ${
                      bloat
                        ? 'border-zinc-900 bg-zinc-900 text-white dark:border-zinc-100 dark:bg-zinc-100 dark:text-zinc-900'
                        : 'border-zinc-300 text-zinc-600 dark:border-zinc-700 dark:text-zinc-400'
                    }`}
                  >
                    Bloat
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      </section>

      {/* Local JSON Backup & Restore */}
      <section className="rounded-2xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950/60">
        <div className="flex items-start justify-between gap-4">
          <div>
            <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
              Local JSON backup & restore
            </h3>
            <p className="mt-1 text-xs leading-relaxed text-zinc-600 dark:text-zinc-400">
              Exports grid layout, dock items, folders, widgets, icon overrides, and OS preferences.
              Third-party <span className="font-mono">AppWidgetHost</span> widgets store component
              names only and may need re-binding on a new device.
            </p>
          </div>
          <span className="shrink-0 font-mono text-[10px] text-zinc-500">schema v2</span>
        </div>

        <div className="mt-4 flex flex-wrap gap-2">
          <button
            type="button"
            onClick={onExportJson}
            className="flex h-9 items-center gap-1.5 rounded-xl px-3.5 text-xs font-medium"
            style={{ backgroundColor: accent, color: onAccent }}
          >
            <Download className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Download JSON</span>
          </button>
          <button
            type="button"
            onClick={handleCopyBackup}
            className="flex h-9 items-center gap-1.5 rounded-xl border border-zinc-300 px-3.5 text-xs font-medium text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
          >
            {copiedJson ? <Check className="h-3.5 w-3.5" /> : <Copy className="h-3.5 w-3.5" />}
            <span>{copiedJson ? 'Copied' : 'Copy JSON'}</span>
          </button>
          <button
            type="button"
            onClick={() => fileInputRef.current?.click()}
            className="flex h-9 items-center gap-1.5 rounded-xl border border-zinc-300 px-3.5 text-xs font-medium text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
          >
            <Upload className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Upload file</span>
          </button>
          <button
            type="button"
            onClick={onSimulateProcessDeath}
            className="flex h-9 items-center gap-1.5 rounded-xl border border-zinc-300 px-3.5 text-xs font-medium text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
          >
            <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Test restore</span>
          </button>
          <input
            ref={fileInputRef}
            type="file"
            accept="application/json,.json"
            onChange={handleFileChange}
            className="hidden"
          />
        </div>

        <div className="mt-4 space-y-2">
          <textarea
            rows={4}
            value={importText}
            onChange={(e) => setImportText(e.target.value)}
            placeholder="Paste exported GridLaunch JSON backup here to validate and restore…"
            className="w-full rounded-xl border border-zinc-300 bg-zinc-50 p-3 font-mono text-[11px] text-zinc-900 placeholder:text-zinc-400 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100"
          />
          <button
            type="button"
            disabled={!importText.trim()}
            onClick={() => handleRestoreFromString(importText)}
            className="h-8 rounded-lg border border-zinc-300 px-3 text-xs font-medium text-zinc-800 hover:bg-zinc-100 disabled:opacity-40 dark:border-zinc-700 dark:text-zinc-200 dark:hover:bg-zinc-800"
          >
            Validate & restore
          </button>
        </div>

        {importStatus && (
          <p
            className={`mt-2.5 text-xs ${
              importStatus.kind === 'ok' ? 'text-emerald-600 dark:text-emerald-400' : 'text-red-500'
            }`}
          >
            {importStatus.text}
          </p>
        )}

        <div className="mt-4 border-t border-zinc-200 pt-3 text-[11px] text-zinc-500 tabular-nums dark:border-zinc-800">
          Last persisted locally: {new Date(state.lastSavedAt).toLocaleTimeString()} · Survives refresh & rotation
        </div>
      </section>
    </div>
  );
}
