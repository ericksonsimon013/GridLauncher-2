import { useRef, useState } from 'react';
import {
  ArrowLeft,
  Check,
  Image,
  Layers,
  Plus,
  Settings,
  Shield,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import type { AppEntry, LauncherState, WallpaperPreset, WallpaperTarget } from '../types/launcher';
import { WALLPAPER_PRESETS, WIDGET_TEMPLATES } from '../data/catalog';
import { AppIconBadge } from './AppIconGlyph';

interface HomeMenuSheetProps {
  isDark: boolean;
  isDefaultLauncher: boolean;
  accentColor: string;
  onAccent: string;
  onClose: () => void;
  onOpenWallpaper: () => void;
  onOpenSettings: () => void;
  onOpenWidgets: () => void;
  onOpenDefaultChooser: () => void;
}

export function HomeMenuSheet({
  isDark,
  isDefaultLauncher,
  accentColor,
  onAccent,
  onClose,
  onOpenWallpaper,
  onOpenSettings,
  onOpenWidgets,
  onOpenDefaultChooser,
}: HomeMenuSheetProps) {
  return (
    <div
      className="absolute inset-0 z-40 flex flex-col justify-end bg-black/20"
      onClick={onClose}
      onContextMenu={(e) => {
        e.preventDefault();
        onClose();
      }}
    >
      <div
        role="dialog"
        aria-label="Home screen quick actions"
        onClick={(e) => e.stopPropagation()}
        className={`animate-sheet-in mx-2.5 mb-2.5 rounded-[26px] border p-3.5 shadow-2xl backdrop-blur-xl ${
          isDark
            ? 'border-white/15 bg-zinc-950/88 text-zinc-100'
            : 'border-zinc-900/10 bg-white/92 text-zinc-900'
        }`}
      >
        <div className="mx-auto mb-2.5 h-1 w-9 rounded-full bg-zinc-500/40" aria-hidden="true" />
        <div className="mb-2.5 flex items-center justify-between px-1">
          <h4 className="text-[11px] font-semibold tracking-wide opacity-75">Home layout</h4>
          <button
            type="button"
            onClick={onClose}
            aria-label="Dismiss home menu"
            className="flex h-6 w-6 items-center justify-center rounded-full opacity-70 hover:opacity-100"
          >
            <X className="h-3.5 w-3.5" aria-hidden="true" />
          </button>
        </div>

        <div className={`grid gap-2 text-[11px] ${!isDefaultLauncher ? 'grid-cols-2' : 'grid-cols-3'}`}>
          <button
            type="button"
            onClick={onOpenWallpaper}
            className={`flex flex-col items-center gap-1.5 rounded-2xl border px-2 py-2.5 transition-colors ${
              isDark
                ? 'border-white/10 bg-white/5 hover:bg-white/10'
                : 'border-zinc-200 bg-zinc-50 hover:bg-zinc-100'
            }`}
          >
            <Image className="h-4 w-4" style={{ color: accentColor }} aria-hidden="true" />
            <span className="font-medium">Wallpaper</span>
          </button>
          <button
            type="button"
            onClick={onOpenWidgets}
            className={`flex flex-col items-center gap-1.5 rounded-2xl border px-2 py-2.5 transition-colors ${
              isDark
                ? 'border-white/10 bg-white/5 hover:bg-white/10'
                : 'border-zinc-200 bg-zinc-50 hover:bg-zinc-100'
            }`}
          >
            <Layers className="h-4 w-4" style={{ color: accentColor }} aria-hidden="true" />
            <span className="font-medium">Widgets</span>
          </button>
          <button
            type="button"
            onClick={onOpenSettings}
            className={`flex flex-col items-center gap-1.5 rounded-2xl border px-2 py-2.5 transition-colors ${
              isDark
                ? 'border-white/10 bg-white/5 hover:bg-white/10'
                : 'border-zinc-200 bg-zinc-50 hover:bg-zinc-100'
            }`}
          >
            <Settings className="h-4 w-4" style={{ color: accentColor }} aria-hidden="true" />
            <span className="font-medium">Launcher settings</span>
          </button>
          {!isDefaultLauncher && (
            <button
              type="button"
              onClick={onOpenDefaultChooser}
              className="flex flex-col items-center gap-1.5 rounded-2xl px-2 py-2.5 font-medium transition-opacity hover:opacity-90"
              style={{ backgroundColor: accentColor, color: onAccent }}
            >
              <Check className="h-4 w-4" aria-hidden="true" />
              <span>Set as default</span>
            </button>
          )}
        </div>
      </div>
    </div>
  );
}

interface WallpaperPickerSheetProps {
  activeWallpaperId: string;
  activeLockWallpaperId: string;
  customWallpaperSrc: string | null;
  customLockWallpaperSrc: string | null;
  isDark: boolean;
  accentColor: string;
  onAccent: string;
  onSelectPreset: (wallpaperId: string, target: WallpaperTarget) => void;
  onUploadCustom: (dataUrl: string, target: WallpaperTarget) => void;
  onClearCustom: (target: WallpaperTarget) => void;
  onClose: () => void;
}

export function WallpaperPickerSheet({
  activeWallpaperId,
  activeLockWallpaperId,
  customWallpaperSrc,
  customLockWallpaperSrc,
  isDark,
  accentColor,
  onAccent,
  onSelectPreset,
  onUploadCustom,
  onClearCustom,
  onClose,
}: WallpaperPickerSheetProps) {
  const inputRef = useRef<HTMLInputElement | null>(null);
  const [target, setTarget] = useState<WallpaperTarget>('both');

  const handlePick = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        onUploadCustom(reader.result, target);
      }
    };
    reader.readAsDataURL(file);
    e.target.value = '';
  };

  const flagLabel =
    target === 'home'
      ? 'WallpaperManager.FLAG_SYSTEM'
      : target === 'lock'
      ? 'WallpaperManager.FLAG_LOCK'
      : 'FLAG_SYSTEM | FLAG_LOCK';

  const hasCustomForTarget =
    target === 'home'
      ? Boolean(customWallpaperSrc)
      : target === 'lock'
      ? Boolean(customLockWallpaperSrc)
      : Boolean(customWallpaperSrc || customLockWallpaperSrc);

  return (
    <div className="absolute inset-0 z-50 flex items-end bg-black/65" onClick={onClose}>
      <div
        onClick={(e) => e.stopPropagation()}
        className={`animate-sheet-in w-full rounded-t-3xl border-t p-4 ${
          isDark ? 'border-zinc-800 bg-zinc-900 text-zinc-100' : 'border-zinc-200 bg-white text-zinc-900'
        }`}
      >
        <div className="mb-3 flex items-center justify-between">
          <div>
            <h4 className="text-sm font-semibold">Set wallpaper</h4>
            <p className="font-mono text-[9px] text-zinc-500">{flagLabel}</p>
          </div>
          <button type="button" onClick={onClose} aria-label="Close wallpaper picker" className="text-zinc-400">
            <X className="h-4 w-4" aria-hidden="true" />
          </button>
        </div>

        {/* Apply Target: Home / Lock / Both */}
        <div className={`mb-3 grid grid-cols-3 gap-1 rounded-xl p-1 text-[11px] font-medium ${isDark ? 'bg-zinc-950' : 'bg-zinc-100'}`}>
          {(
            [
              { id: 'home', label: 'Home' },
              { id: 'lock', label: 'Lock Screen' },
              { id: 'both', label: 'Both' },
            ] as { id: WallpaperTarget; label: string }[]
          ).map((opt) => (
            <button
              key={opt.id}
              type="button"
              onClick={() => setTarget(opt.id)}
              className={`rounded-lg py-1.5 transition-colors ${
                target === opt.id
                  ? isDark
                    ? 'bg-zinc-800 text-zinc-100'
                    : 'bg-white text-zinc-900 shadow-xs'
                  : 'opacity-65 hover:opacity-100'
              }`}
            >
              {opt.label}
            </button>
          ))}
        </div>

        <div className="grid grid-cols-5 gap-2">
          {WALLPAPER_PRESETS.map((wp: WallpaperPreset) => {
            const isHome = !customWallpaperSrc && wp.id === activeWallpaperId;
            const isLock = !customLockWallpaperSrc && wp.id === activeLockWallpaperId;
            const active =
              target === 'home' ? isHome : target === 'lock' ? isLock : isHome && isLock;
            return (
              <button
                key={wp.id}
                type="button"
                onClick={() => {
                  onClearCustom(target);
                  onSelectPreset(wp.id, target);
                }}
                className="relative aspect-[9/14] overflow-hidden rounded-xl border"
                style={{ borderColor: active ? accentColor : isDark ? '#3f3f46' : '#d4d4d8' }}
              >
                {wp.src ? (
                  <img src={wp.src} alt={wp.name} referrerPolicy="no-referrer" className="h-full w-full object-cover" />
                ) : (
                  <div className="flex h-full w-full items-center justify-center bg-black text-[9px] text-zinc-400">
                    OLED
                  </div>
                )}
                {(isHome || isLock) && (
                  <span className="absolute left-1 top-1 rounded bg-black/70 px-1 py-0.5 text-[7px] font-semibold text-white">
                    {isHome && isLock ? 'H+L' : isHome ? 'H' : 'L'}
                  </span>
                )}
                {active && (
                  <span
                    className="absolute bottom-1 right-1 flex h-4 w-4 items-center justify-center rounded-full"
                    style={{ backgroundColor: accentColor, color: onAccent }}
                  >
                    <Check className="h-2.5 w-2.5" aria-hidden="true" />
                  </span>
                )}
              </button>
            );
          })}
        </div>

        <div className="mt-3 flex gap-2">
          <button
            type="button"
            onClick={() => inputRef.current?.click()}
            className="flex h-9 flex-1 items-center justify-center gap-1.5 rounded-xl text-xs font-medium"
            style={{ backgroundColor: accentColor, color: onAccent }}
          >
            <Upload className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Pick photo ({target === 'both' ? 'Both' : target === 'lock' ? 'Lock' : 'Home'})</span>
          </button>
          {hasCustomForTarget && (
            <button
              type="button"
              onClick={() => onClearCustom(target)}
              className={`h-9 rounded-xl border px-3 text-xs font-medium ${
                isDark ? 'border-zinc-700 text-zinc-300' : 'border-zinc-300 text-zinc-700'
              }`}
            >
              Reset
            </button>
          )}
          <input ref={inputRef} type="file" accept="image/*" onChange={handlePick} className="hidden" />
        </div>
      </div>
    </div>
  );
}

interface WidgetPickerSheetProps {
  isDark: boolean;
  accentColor: string;
  onAddWidget: (templateIndex: number) => void;
  onClose: () => void;
}

export function WidgetPickerSheet({ isDark, accentColor, onAddWidget, onClose }: WidgetPickerSheetProps) {
  return (
    <div className="absolute inset-0 z-50 flex items-end bg-black/60 backdrop-blur-xs" onClick={onClose}>
      <div
        onClick={(e) => e.stopPropagation()}
        className={`animate-sheet-in max-h-[75%] w-full overflow-y-auto rounded-t-3xl border-t p-4 ${
          isDark ? 'border-zinc-800 bg-zinc-900 text-zinc-100' : 'border-zinc-200 bg-white text-zinc-900'
        }`}
      >
        <div className="mb-3 flex items-center justify-between">
          <div>
            <h4 className="text-sm font-semibold">Widget picker</h4>
            <p className="text-[10px] text-zinc-500">AppWidgetHost & built-in glance panels</p>
          </div>
          <button type="button" onClick={onClose} aria-label="Close widget picker" className="text-zinc-400">
            <X className="h-4 w-4" aria-hidden="true" />
          </button>
        </div>

        <div className="space-y-2">
          {WIDGET_TEMPLATES.map((tpl, idx) => (
            <button
              key={tpl.providerComponent}
              type="button"
              onClick={() => {
                onAddWidget(idx);
                onClose();
              }}
              className={`flex w-full items-center justify-between rounded-xl border px-3 py-2.5 text-left ${
                isDark ? 'border-zinc-800 bg-zinc-950/60 hover:bg-zinc-800' : 'border-zinc-200 bg-zinc-50 hover:bg-zinc-100'
              }`}
            >
              <div className="min-w-0">
                <div className="text-xs font-semibold">{tpl.title}</div>
                <div className="text-[10px] text-zinc-500">
                  {tpl.subtitle} · {tpl.colSpan}×{tpl.rowSpan}
                </div>
              </div>
              <Plus className="h-4 w-4 shrink-0" style={{ color: accentColor }} aria-hidden="true" />
            </button>
          ))}
        </div>
      </div>
    </div>
  );
}

interface UninstallConfirmDialogProps {
  app: AppEntry;
  displayLabel: string;
  isDark: boolean;
  onConfirm: () => void;
  onCancel: () => void;
}

export function UninstallConfirmDialog({
  app,
  displayLabel,
  isDark,
  onConfirm,
  onCancel,
}: UninstallConfirmDialogProps) {
  return (
    <div className="absolute inset-0 z-50 flex items-center justify-center bg-black/70 p-5 backdrop-blur-sm">
      <div
        className={`animate-modal-in w-full max-w-[290px] rounded-3xl border p-5 shadow-2xl ${
          isDark ? 'border-zinc-800 bg-zinc-900 text-zinc-100' : 'border-zinc-200 bg-white text-zinc-900'
        }`}
      >
        <div className="flex items-start gap-2.5">
          <Trash2 className="mt-0.5 h-5 w-5 shrink-0 text-red-400" aria-hidden="true" />
          <div>
            <h4 className="text-sm font-semibold">Uninstall {displayLabel}?</h4>
            <p className="mt-1 font-mono text-[9px] text-zinc-500">
              ACTION_DELETE · REQUEST_DELETE_PACKAGES
            </p>
            <p className="mt-2 text-xs leading-relaxed opacity-85">
              Removes <span className="font-mono text-[10px]">{app.packageName}</span> from your
              device and clears its home screen shortcut.
            </p>
          </div>
        </div>
        <div className="mt-4 flex gap-2">
          <button
            type="button"
            onClick={onCancel}
            className={`h-9 flex-1 rounded-xl border text-xs font-medium ${
              isDark ? 'border-zinc-700 text-zinc-300' : 'border-zinc-300 text-zinc-700'
            }`}
          >
            Cancel
          </button>
          <button
            type="button"
            onClick={onConfirm}
            className="h-9 flex-1 rounded-xl bg-red-600 text-xs font-medium text-white hover:bg-red-500"
          >
            Uninstall
          </button>
        </div>
      </div>
    </div>
  );
}

interface AppInfoViewProps {
  app: AppEntry;
  displayLabel: string;
  state: LauncherState;
  isDark: boolean;
  accentColor: string;
  onBack: () => void;
  onRequestUninstall: () => void;
  onNotify: (msg: string) => void;
}

export function AppInfoView({
  app,
  displayLabel,
  state,
  isDark,
  accentColor,
  onBack,
  onRequestUninstall,
  onNotify,
}: AppInfoViewProps) {
  return (
    <div
      className={`animate-sheet-in absolute inset-0 z-50 flex flex-col ${
        state.theme === 'amoled'
          ? 'bg-black text-zinc-100'
          : isDark
          ? 'bg-zinc-950 text-zinc-100'
          : 'bg-[#f8f7f4] text-zinc-900'
      }`}
    >
      <div className="flex items-center gap-2 border-b border-zinc-200/80 px-4 pb-3 pt-4 dark:border-zinc-800">
        <button type="button" onClick={onBack} aria-label="Back" className="flex h-8 w-8 items-center justify-center rounded-lg hover:bg-zinc-800/40">
          <ArrowLeft className="h-4 w-4" aria-hidden="true" />
        </button>
        <div>
          <h4 className="text-sm font-semibold">App info</h4>
          <p className="font-mono text-[9px] text-zinc-500">ACTION_APPLICATION_DETAILS_SETTINGS</p>
        </div>
      </div>

      <div className="thin-scroll flex-1 space-y-5 overflow-y-auto p-5">
        <div className="flex items-center gap-3.5">
          <AppIconBadge
            app={app}
            theme={state.theme}
            shape={state.grid.iconShape}
            iconPackId={state.os.iconPackId}
            size="lg"
            materialYouAccent={accentColor}
            materialYouEnabled={state.materialYouEnabled}
          />
          <div className="min-w-0">
            <div className="truncate font-display text-lg font-semibold">{displayLabel}</div>
            <div className="truncate font-mono text-[10px] text-zinc-500">{app.packageName}</div>
            <div className="mt-0.5 text-[10px] text-zinc-500">
              {app.isSystem ? 'Protected system app' : 'User-installed app'}
            </div>
          </div>
        </div>

        <div className="grid grid-cols-2 gap-2 text-xs">
          <button
            type="button"
            disabled={app.isSystem}
            onClick={onRequestUninstall}
            className="h-9 rounded-xl border border-red-500/40 font-medium text-red-400 disabled:cursor-not-allowed disabled:opacity-35"
          >
            {app.isSystem ? 'System protected' : 'Uninstall'}
          </button>
          <button
            type="button"
            onClick={() => onNotify(`Stopped process for ${displayLabel}`)}
            className={`h-9 rounded-xl border font-medium ${isDark ? 'border-zinc-700' : 'border-zinc-300'}`}
          >
            Force stop
          </button>
        </div>

        <div className={`divide-y rounded-xl border text-xs ${isDark ? 'divide-zinc-800 border-zinc-800 bg-zinc-900/50' : 'divide-zinc-200 border-zinc-200 bg-white'}`}>
          <div className="flex justify-between px-3 py-2.5">
            <span className="text-zinc-500">Category</span>
            <span>{app.category}</span>
          </div>
          <div className="flex justify-between px-3 py-2.5 tabular-nums">
            <span className="text-zinc-500">Session launches</span>
            <span>{state.usageCounts[app.id] ?? 0}</span>
          </div>
          <div className="flex justify-between px-3 py-2.5">
            <span className="text-zinc-500">Storage & cache</span>
            <button
              type="button"
              onClick={() => onNotify(`Cleared local cache for ${displayLabel}`)}
              className="underline"
              style={{ color: accentColor }}
            >
              Clear cache
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}

interface PermissionsGuideModalProps {
  state: LauncherState;
  isDark: boolean;
  accentColor: string;
  onAccent: string;
  onClose: () => void;
  onOpenDefaultChooser: () => void;
  onRequestAccessibility: () => void;
  onToggleUsageAccess: () => void;
  onToggleNotificationAccess: () => void;
}

export function PermissionsGuideModal({
  state,
  isDark,
  accentColor,
  onAccent,
  onClose,
  onOpenDefaultChooser,
  onRequestAccessibility,
  onToggleUsageAccess,
  onToggleNotificationAccess,
}: PermissionsGuideModalProps) {
  return (
    <div className="absolute inset-0 z-50 flex items-center justify-center bg-black/70 p-4 backdrop-blur-sm">
      <div
        className={`animate-modal-in max-h-[88%] w-full max-w-[320px] overflow-y-auto rounded-3xl border p-5 shadow-2xl ${
          isDark ? 'border-zinc-800 bg-zinc-900 text-zinc-100' : 'border-zinc-200 bg-white text-zinc-900'
        }`}
      >
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-2">
            <Shield className="h-5 w-5 shrink-0" style={{ color: accentColor }} aria-hidden="true" />
            <h4 className="text-sm font-semibold">Launcher permissions guide</h4>
          </div>
          <button type="button" onClick={onClose} aria-label="Close guide" className="text-zinc-400">
            <X className="h-4 w-4" aria-hidden="true" />
          </button>
        </div>

        <p className="mt-2 text-[11px] leading-relaxed text-zinc-500">
          GridLaunch requests only legitimate launcher permissions with zero DeviceAdmin lock
          calls. Optional access is never forced.
        </p>

        <div className="mt-3 space-y-2.5 text-[11px]">
          <GuideRow
            title="Installed apps (QUERY_ALL_PACKAGES)"
            desc="Populates your app drawer and instant search."
            status="Active"
          />
          <GuideRow
            title="Default home role"
            desc="Returns cleanly to GridLaunch when pressing Home."
            status={state.isDefaultLauncher ? 'Default' : 'Set'}
            onClick={onOpenDefaultChooser}
            accent={accentColor}
          />
          <GuideRow
            title="Uninstall (REQUEST_DELETE_PACKAGES)"
            desc="Lets you launch Android’s standard uninstall confirmation."
            status="Ready"
          />
          <GuideRow
            title="Usage Access (optional)"
            desc="Enables accurate recent & most-used app sorting."
            status={state.os.usageAccessGranted ? 'On' : 'Enable'}
            onClick={onToggleUsageAccess}
            accent={accentColor}
          />
          <GuideRow
            title="Notification Access (optional)"
            desc="Unread badges with Android 15+ OTP redaction."
            status={state.os.notificationListenerEnabled ? 'On' : 'Enable'}
            onClick={onToggleNotificationAccess}
            accent={accentColor}
          />
          <GuideRow
            title="Accessibility (optional)"
            desc="Strictly double-tap to lock/sleep. Never reads screen text."
            status={state.os.accessibilityLockEnabled ? 'On' : 'Review'}
            onClick={onRequestAccessibility}
            accent={accentColor}
          />
        </div>

        <button
          type="button"
          onClick={onClose}
          className="mt-4 h-9 w-full rounded-xl text-xs font-medium"
          style={{ backgroundColor: accentColor, color: onAccent }}
        >
          Done
        </button>
      </div>
    </div>
  );
}

function GuideRow({
  title,
  desc,
  status,
  onClick,
  accent,
}: {
  title: string;
  desc: string;
  status: string;
  onClick?: () => void;
  accent?: string;
}) {
  return (
    <div className="flex items-start justify-between gap-2 rounded-xl border border-zinc-500/20 p-2.5">
      <div className="min-w-0">
        <div className="font-medium">{title}</div>
        <div className="text-[10px] opacity-70">{desc}</div>
      </div>
      {onClick ? (
        <button
          type="button"
          onClick={onClick}
          className="shrink-0 rounded-md border border-zinc-400/40 px-2 py-0.5 text-[10px] font-medium"
          style={{ color: accent }}
        >
          {status}
        </button>
      ) : (
        <span className="shrink-0 text-[10px] opacity-60">{status}</span>
      )}
    </div>
  );
}
