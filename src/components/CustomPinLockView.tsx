import { Delete, Fingerprint, Lock, X } from 'lucide-react';
import type { LockAccentPreset, LockScreenStyleConfig } from '../types/launcher';
import { WALLPAPER_PRESETS } from '../data/catalog';

interface CustomPinLockViewProps {
  title: string;
  pinValue: string;
  pinError: string;
  biometricEnabled: boolean;
  biometricBusy: boolean;
  isDark: boolean;
  defaultAccent: string;
  defaultOnAccent: string;
  lockWallpaperId: string;
  customLockWallpaperSrc: string | null;
  styleConfig: LockScreenStyleConfig;
  lowEndPerformanceMode: boolean;
  timeString: string;
  dateString: string;
  onDigit: (digit: string) => void;
  onBackspace: () => void;
  onBiometric: () => void;
  onCancel: () => void;
}

const ACCENT_HEX: Record<Exclude<LockAccentPreset, 'auto'>, { bg: string; fg: string }> = {
  emerald: { bg: '#34d399', fg: '#052e16' },
  amber: { bg: '#fbbf24', fg: '#271702' },
  slate: { bg: '#94a3b8', fg: '#0f172a' },
  rose: { bg: '#fb7185', fg: '#4c0519' },
};

export function resolveLockAccent(
  preset: LockAccentPreset,
  defaultAccent: string,
  defaultOnAccent: string
) {
  if (preset === 'auto') return { accent: defaultAccent, onAccent: defaultOnAccent };
  const match = ACCENT_HEX[preset];
  return { accent: match.bg, onAccent: match.fg };
}

/**
 * GridLaunch's own internal PIN / password screen for Hidden Apps Vault & App Lock.
 * Strictly internal — NEVER uses SYSTEM_ALERT_WINDOW or intercepts Android's Keyguard.
 */
export function CustomPinLockView({
  title,
  pinValue,
  pinError,
  biometricEnabled,
  biometricBusy,
  isDark,
  defaultAccent,
  defaultOnAccent,
  lockWallpaperId,
  customLockWallpaperSrc,
  styleConfig,
  lowEndPerformanceMode,
  timeString,
  dateString,
  onDigit,
  onBackspace,
  onBiometric,
  onCancel,
}: CustomPinLockViewProps) {
  const { accent, onAccent } = resolveLockAccent(
    styleConfig.accentPreset,
    defaultAccent,
    defaultOnAccent
  );

  const lockWp = WALLPAPER_PRESETS.find((w) => w.id === lockWallpaperId);
  const bgSrc = customLockWallpaperSrc ?? lockWp?.src ?? null;
  const showWp =
    (styleConfig.bgStyle === 'wallpaper' || styleConfig.bgStyle === 'blur') && Boolean(bgSrc);
  const useBlur = styleConfig.bgStyle === 'blur' && !lowEndPerformanceMode;

  const isAmoled = styleConfig.bgStyle === 'amoled';
  const forceLightText = isAmoled || showWp || isDark;

  const keyClass =
    styleConfig.keypadStyle === 'circle'
      ? `flex h-12 w-12 items-center justify-center rounded-full border text-base font-medium transition-colors ${
          forceLightText
            ? 'border-white/20 bg-white/10 text-white active:bg-white/25'
            : 'border-zinc-300 bg-white/80 text-zinc-900 active:bg-zinc-200'
        }`
      : styleConfig.keypadStyle === 'grid'
      ? `flex h-11 w-full items-center justify-center rounded-xl border text-base font-medium transition-colors ${
          forceLightText
            ? 'border-white/15 bg-black/35 text-white active:bg-white/15'
            : 'border-zinc-300 bg-white/90 text-zinc-900 active:bg-zinc-200'
        }`
      : `flex h-11 w-12 items-center justify-center rounded-lg text-lg font-medium transition-opacity active:opacity-60 ${
          forceLightText ? 'text-white' : 'text-zinc-900'
        }`;

  const canShowBio = biometricEnabled && styleConfig.biometricLayout !== 'hidden';

  return (
    <div
      className={`animate-modal-in absolute inset-0 z-50 flex flex-col justify-between overflow-hidden px-6 pb-6 pt-5 ${
        isAmoled
          ? 'bg-black text-white'
          : showWp
          ? 'bg-zinc-950 text-white'
          : isDark
          ? 'bg-zinc-950/95 text-zinc-100'
          : 'bg-[#f6f5f2]/96 text-zinc-900'
      }`}
    >
      {/* Optional Lock-Screen Wallpaper Layer (no blur in low-RAM mode) */}
      {showWp && bgSrc && (
        <>
          <img
            src={bgSrc}
            alt="Vault lock background"
            referrerPolicy="no-referrer"
            className={`pointer-events-none absolute inset-0 h-full w-full object-cover ${
              useBlur ? 'scale-105 blur-md' : ''
            }`}
          />
          <div className="pointer-events-none absolute inset-0 bg-black/62" />
        </>
      )}

      {/* Top Action */}
      <div className="relative z-10 flex items-center justify-between">
        <span className="inline-flex items-center gap-1.5 text-[10px] font-medium opacity-75">
          <Lock className="h-3 w-3" style={{ color: accent }} aria-hidden="true" />
          <span>GridLaunch Vault Lock</span>
        </span>
        <button
          type="button"
          onClick={onCancel}
          aria-label="Cancel unlock"
          className="flex h-7 w-7 items-center justify-center rounded-full opacity-75 hover:opacity-100"
        >
          <X className="h-4 w-4" aria-hidden="true" />
        </button>
      </div>

      {/* Clock / Greeting & PIN Dots */}
      <div className="relative z-10 my-auto flex flex-col items-center text-center">
        {styleConfig.showClock && (
          <div className="mb-3">
            <div className="font-display text-4xl font-semibold tracking-tight tabular-nums">
              {timeString.replace(/\s?(AM|PM)/i, '')}
            </div>
            <div className="text-[11px] opacity-70">{dateString}</div>
          </div>
        )}

        <div className="text-sm font-semibold">{styleConfig.greetingText || title}</div>
        <div className="mt-0.5 text-[11px] opacity-70">{title}</div>

        {/* 4-dot PIN indicator */}
        <div className="mt-4 flex items-center gap-3" aria-label={`Entered ${pinValue.length} of 4 digits`}>
          {[0, 1, 2, 3].map((idx) => {
            const filled = idx < pinValue.length;
            return (
              <span
                key={idx}
                className="h-3 w-3 rounded-full border transition-colors"
                style={
                  filled
                    ? { backgroundColor: accent, borderColor: accent }
                    : { borderColor: forceLightText ? 'rgba(255,255,255,0.45)' : 'rgba(24,24,27,0.35)' }
                }
              />
            );
          })}
        </div>

        {pinError && <p className="mt-2.5 text-[11px] font-medium text-red-400">{pinError}</p>}

        {/* Dedicated Pill Biometric Button Layout */}
        {canShowBio && styleConfig.biometricLayout === 'pill' && (
          <button
            type="button"
            onClick={onBiometric}
            disabled={biometricBusy}
            className="mt-4 inline-flex h-8 items-center gap-1.5 rounded-full px-3.5 text-[11px] font-medium"
            style={{ backgroundColor: accent, color: onAccent }}
          >
            <Fingerprint className="h-3.5 w-3.5" aria-hidden="true" />
            <span>{biometricBusy ? 'Verifying…' : 'Unlock with biometrics'}</span>
          </button>
        )}
      </div>

      {/* Numeric Keypad */}
      <div className="relative z-10 mx-auto w-full max-w-[232px]">
        <div
          className={`grid grid-cols-3 justify-items-center ${
            styleConfig.keypadStyle === 'grid' ? 'gap-2' : 'gap-y-2.5 gap-x-4'
          }`}
        >
          {['1', '2', '3', '4', '5', '6', '7', '8', '9'].map((d) => (
            <button key={d} type="button" onClick={() => onDigit(d)} className={keyClass}>
              {d}
            </button>
          ))}

          {/* Bottom-left: Inline biometric OR empty spacer */}
          {canShowBio && styleConfig.biometricLayout === 'inline' ? (
            <button
              type="button"
              onClick={onBiometric}
              disabled={biometricBusy}
              aria-label="Use BiometricPrompt"
              className={keyClass}
              style={{ color: accent }}
            >
              <Fingerprint className="h-5 w-5" aria-hidden="true" />
            </button>
          ) : (
            <span className="h-11 w-12" aria-hidden="true" />
          )}

          <button type="button" onClick={() => onDigit('0')} className={keyClass}>
            0
          </button>

          <button
            type="button"
            onClick={onBackspace}
            aria-label="Backspace"
            className={keyClass}
          >
            <Delete className="h-4 w-4" aria-hidden="true" />
          </button>
        </div>
      </div>
    </div>
  );
}
