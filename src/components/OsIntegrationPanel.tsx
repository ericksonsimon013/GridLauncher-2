import { useMemo } from 'react';
import {
  Bell,
  Check,
  Clock,
  Focus,
  Layers,
  Lock,
  Package,
  Palette,
  Plus,
  Rss,
  ShieldAlert,
  Trash2,
  Type,
} from 'lucide-react';
import type {
  AcceptanceChecks,
  FocusModeId,
  IconPackId,
  IconShape,
  LauncherState,
  LeftScreenMode,
  SwipeActionType,
  WallpaperPreset,
} from '../types/launcher';
import {
  APP_CATALOG,
  ICON_PACK_PRESETS,
  RELEASE_ASSET_PACKS,
  WIDGET_TEMPLATES,
} from '../data/catalog';

interface OsIntegrationPanelProps {
  state: LauncherState;
  activeWallpaper: WallpaperPreset;
  onAddWidget: (templateIndex: number) => void;
  onResizeWidget: (widgetId: string, colSpan: number, rowSpan: number) => void;
  onToggleWidgetStack: (widgetId: string) => void;
  onRemoveWidget: (widgetId: string) => void;
  onUpdateOs: (patch: Partial<LauncherState['os']>) => void;
  onUpdateIconShape: (shape: IconShape) => void;
  onRequestAccessibilityEnable: () => void;
  onToggleCheck: (key: keyof AcceptanceChecks) => void;
  onOpenBackupTab: () => void;
  onOpenKotlinTab: () => void;
}

const CHECK_ITEMS: { key: keyof AcceptanceChecks; label: string; hint: string }[] = [
  {
    key: 'apkSizeChecked',
    label: 'Release APK asset budget >= 50 MB',
    hint: 'Original wallpapers, theme icon packs, masks, and OFL fonts — zero padding bytes.',
  },
  {
    key: 'defaultLauncherChecked',
    label: 'Default launcher intent verified',
    hint: 'Set GridLaunch as default via CATEGORY_HOME chooser.',
  },
  {
    key: 'widgetsChecked',
    label: 'Bind, resize, and stack widgets',
    hint: 'Test third-party AppWidgetHost view sizing and overlapping stack layer switching.',
  },
  {
    key: 'searchGesturesChecked',
    label: 'Search, gestures, badges, and focus mode',
    hint: 'Try double-tap lock, hotkeys, OTP redaction, left feed, and minimalist text-only mode.',
  },
  {
    key: 'backupRestoreChecked',
    label: 'Backup export & import (widget re-bind notice)',
    hint: 'Export v2 JSON and confirm third-party widget re-binding note is preserved.',
  },
  {
    key: 'forceCloseChecked',
    label: 'Force-close & reopen with zero crashes',
    hint: 'Verify state reloads cleanly from local storage with zero lost layout data.',
  },
];

export function OsIntegrationPanel({
  state,
  activeWallpaper,
  onAddWidget,
  onResizeWidget,
  onToggleWidgetStack,
  onRemoveWidget,
  onUpdateOs,
  onUpdateIconShape,
  onRequestAccessibilityEnable,
  onToggleCheck,
  onOpenBackupTab,
  onOpenKotlinTab,
}: OsIntegrationPanelProps) {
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

  const totalPackMb = useMemo(() => {
    const selected = RELEASE_ASSET_PACKS.filter((p) =>
      state.os.enabledAssetPackIds.includes(p.id)
    );
    return Math.round(selected.reduce((sum, p) => sum + p.sizeMb, 0) * 10) / 10;
  }, [state.os.enabledAssetPackIds]);

  const meets50Mb = totalPackMb >= 50;

  const toggleAssetPack = (packId: string, required: boolean) => {
    if (required) return;
    const exists = state.os.enabledAssetPackIds.includes(packId);
    onUpdateOs({
      enabledAssetPackIds: exists
        ? state.os.enabledAssetPackIds.filter((id) => id !== packId)
        : [...state.os.enabledAssetPackIds, packId],
    });
  };

  return (
    <div className="space-y-6">
      {/* Widgets & Glance Panels */}
      <section className="rounded-2xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950/60">
        <div className="mb-3 flex items-center justify-between">
          <div>
            <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
              Widgets & glance panels
            </h3>
            <p className="mt-0.5 text-[11px] text-zinc-500 dark:text-zinc-400">
              Resize, stack, or bind third-party <span className="font-mono">AppWidgetHost</span> views.
            </p>
          </div>
          <Layers className="h-4 w-4 text-zinc-400" aria-hidden="true" />
        </div>

        {/* User-configured optional weather city */}
        <div className="mb-3">
          <label className="mb-1 block text-[11px] font-medium text-zinc-600 dark:text-zinc-400">
            Weather location (blank = clock only)
          </label>
          <input
            type="text"
            value={state.os.weatherCity}
            onChange={(e) => onUpdateOs({ weatherCity: e.target.value })}
            placeholder="e.g. Seattle (optional)"
            maxLength={28}
            className="h-9 w-full rounded-xl border border-zinc-300 bg-zinc-50 px-3 text-xs text-zinc-900 placeholder:text-zinc-400 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100"
          />
        </div>

        {/* Active Widgets List */}
        <div className="divide-y divide-zinc-200 dark:divide-zinc-800">
          {state.widgets.map((w) => (
            <div key={w.id} className="space-y-2 py-2.5">
              <div className="flex items-start justify-between gap-2">
                <div className="min-w-0">
                  <div className="truncate text-xs font-medium text-zinc-900 dark:text-zinc-100">
                    {w.title}{' '}
                    <span className="font-normal text-zinc-500">
                      · {w.isThirdParty ? '3P widget' : 'Glance'}
                    </span>
                  </div>
                  <div className="truncate font-mono text-[10px] text-zinc-500">
                    {w.colSpan}×{w.rowSpan} · {w.stackGroupId ? 'Stacked layer' : 'Standalone'}
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => onRemoveWidget(w.id)}
                  aria-label={`Remove ${w.title}`}
                  className="text-zinc-400 hover:text-red-400"
                >
                  <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                </button>
              </div>
              <div className="flex flex-wrap items-center gap-1.5 text-[11px]">
                <button
                  type="button"
                  onClick={() => onResizeWidget(w.id, w.colSpan >= 4 ? 2 : w.colSpan + 1, w.rowSpan)}
                  className="rounded-md border border-zinc-300 px-2 py-0.5 text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
                >
                  Width {w.colSpan}
                </button>
                <button
                  type="button"
                  onClick={() => onResizeWidget(w.id, w.colSpan, w.rowSpan >= 2 ? 1 : 2)}
                  className="rounded-md border border-zinc-300 px-2 py-0.5 text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
                >
                  Height {w.rowSpan}
                </button>
                <button
                  type="button"
                  onClick={() => onToggleWidgetStack(w.id)}
                  className="rounded-md border px-2 py-0.5 font-medium"
                  style={
                    w.stackGroupId
                      ? { borderColor: accent, color: accent }
                      : { borderColor: isDark ? '#3f3f46' : '#d4d4d8', color: isDark ? '#a1a1aa' : '#52525b' }
                  }
                >
                  {w.stackGroupId ? 'Unstack' : 'Stack'}
                </button>
              </div>
            </div>
          ))}
        </div>

        {/* Add Widget Templates */}
        <div className="mt-3 flex flex-wrap gap-1.5 border-t border-zinc-200 pt-3 dark:border-zinc-800">
          {WIDGET_TEMPLATES.map((tpl, idx) => (
            <button
              key={tpl.providerComponent}
              type="button"
              onClick={() => onAddWidget(idx)}
              className="flex items-center gap-1 rounded-lg border border-zinc-300 px-2.5 py-1 text-[11px] font-medium text-zinc-700 hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
            >
              <Plus className="h-3 w-3" aria-hidden="true" />
              <span>{tpl.title}</span>
            </button>
          ))}
        </div>
        <p className="mt-2.5 text-[11px] text-zinc-500">
          Note: Backups store third-party widget component names and spans; re-bind on a new device via Android’s widget picker.{' '}
          <button
            type="button"
            onClick={onOpenBackupTab}
            className="underline underline-offset-2"
            style={{ color: accent }}
          >
            Open Backup
          </button>
        </p>
      </section>

      {/* Gestures, Accessibility & Badges */}
      <section className="rounded-2xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950/60">
        <div className="mb-3 flex items-center justify-between">
          <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
            Gestures, badges & OS hooks
          </h3>
          <Bell className="h-4 w-4 text-zinc-400" aria-hidden="true" />
        </div>

        <div className="space-y-3 text-xs">
          {/* AccessibilityService Double-Tap Lock */}
          <div className="flex items-start justify-between gap-3">
            <div>
              <div className="font-medium text-zinc-900 dark:text-zinc-100">
                Double-tap to lock/sleep
              </div>
              <div className="text-[11px] text-zinc-500 dark:text-zinc-400">
                Uses <span className="font-mono">AccessibilityService</span> with explicit disclosure.
              </div>
            </div>
            <button
              type="button"
              onClick={() => {
                if (state.os.accessibilityLockEnabled) {
                  onUpdateOs({ accessibilityLockEnabled: false });
                } else {
                  onRequestAccessibilityEnable();
                }
              }}
              className="shrink-0 rounded-lg border px-2.5 py-1 text-[11px] font-medium"
              style={
                state.os.accessibilityLockEnabled
                  ? { backgroundColor: accent, borderColor: accent, color: onAccent }
                  : { borderColor: isDark ? '#3f3f46' : '#d4d4d8', color: isDark ? '#e4e4e7' : '#27272a' }
              }
            >
              {state.os.accessibilityLockEnabled ? 'Enabled' : 'Enable'}
            </button>
          </div>

          {/* NotificationListenerService Badges */}
          <div className="flex items-start justify-between gap-3 border-t border-zinc-200 pt-3 dark:border-zinc-800">
            <div>
              <div className="font-medium text-zinc-900 dark:text-zinc-100">
                Notification unread badges
              </div>
              <div className="text-[11px] text-zinc-500 dark:text-zinc-400">
                Optional <span className="font-mono">NotificationListenerService</span> previews.
              </div>
            </div>
            <button
              type="button"
              onClick={() =>
                onUpdateOs({ notificationListenerEnabled: !state.os.notificationListenerEnabled })
              }
              className="shrink-0 rounded-lg border px-2.5 py-1 text-[11px] font-medium"
              style={
                state.os.notificationListenerEnabled
                  ? { backgroundColor: accent, borderColor: accent, color: onAccent }
                  : { borderColor: isDark ? '#3f3f46' : '#d4d4d8', color: isDark ? '#e4e4e7' : '#27272a' }
              }
            >
              {state.os.notificationListenerEnabled ? 'Enabled' : 'Enable'}
            </button>
          </div>

          {/* Android 15+ OTP Protection */}
          <div className="flex items-start justify-between gap-3">
            <div>
              <div className="font-medium text-zinc-900 dark:text-zinc-100">
                Android 15+ OTP redaction
              </div>
              <div className="text-[11px] text-zinc-500 dark:text-zinc-400">
                Masks verification codes and sensitive previews on badges/feed.
              </div>
            </div>
            <button
              type="button"
              onClick={() => onUpdateOs({ otpRedactionEnabled: !state.os.otpRedactionEnabled })}
              className="shrink-0 rounded-lg border border-zinc-300 px-2.5 py-1 text-[11px] font-medium text-zinc-700 dark:border-zinc-700 dark:text-zinc-300"
            >
              {state.os.otpRedactionEnabled ? 'Protected' : 'Off'}
            </button>
          </div>

          {/* Swipe-Up Gesture Action */}
          <div className="border-t border-zinc-200 pt-3 dark:border-zinc-800">
            <label className="mb-1.5 block text-[11px] font-medium text-zinc-600 dark:text-zinc-400">
              Icon / folder swipe-up action
            </label>
            <select
              value={state.os.swipeUpAction}
              onChange={(e) => onUpdateOs({ swipeUpAction: e.target.value as SwipeActionType })}
              className="h-9 w-full rounded-xl border border-zinc-300 bg-zinc-50 px-3 text-xs text-zinc-900 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-100"
            >
              <option value="open-settings">Open app menu & overrides</option>
              <option value="launch-notes">Launch Notes scratchpad</option>
              <option value="toggle-lock">Toggle app lock state</option>
              <option value="none">Disabled</option>
            </select>
          </div>

          {/* Hotkeys */}
          <div className="flex items-center justify-between pt-1">
            <span className="text-zinc-700 dark:text-zinc-300">
              Hardware hotkeys (<span className="font-mono text-[10px]">/ H D F L M</span>)
            </span>
            <button
              type="button"
              onClick={() => onUpdateOs({ hotkeysEnabled: !state.os.hotkeysEnabled })}
              className="font-medium"
              style={{ color: state.os.hotkeysEnabled ? accent : undefined }}
            >
              {state.os.hotkeysEnabled ? 'On' : 'Off'}
            </button>
          </div>
        </div>
      </section>

      {/* Left Screen, Focus Mode, Text-Only & Timers */}
      <section className="rounded-2xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950/60">
        <div className="mb-3 flex items-center justify-between">
          <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
            Focus, feed & minimalist mode
          </h3>
          <Focus className="h-4 w-4 text-zinc-400" aria-hidden="true" />
        </div>

        <div className="space-y-4">
          <div>
            <div className="mb-1.5 flex items-center gap-1.5 text-[11px] font-medium text-zinc-600 dark:text-zinc-400">
              <Rss className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Left-screen panel</span>
            </div>
            <div className="grid grid-cols-3 gap-1 rounded-lg bg-zinc-100 p-1 dark:bg-zinc-900">
              {(['rss', 'suggestions', 'off'] as LeftScreenMode[]).map((mode) => (
                <button
                  key={mode}
                  type="button"
                  onClick={() => onUpdateOs({ leftScreenMode: mode })}
                  className={`rounded-md py-1.5 text-xs font-medium transition-colors ${
                    state.os.leftScreenMode === mode
                      ? 'bg-white text-zinc-900 shadow-xs dark:bg-zinc-800 dark:text-zinc-100'
                      : 'text-zinc-600 dark:text-zinc-400'
                  }`}
                >
                  {mode === 'rss' ? 'RSS Feed' : mode === 'suggestions' ? 'Smart' : 'Off'}
                </button>
              ))}
            </div>
          </div>

          <div>
            <div className="mb-1.5 flex items-center gap-1.5 text-[11px] font-medium text-zinc-600 dark:text-zinc-400">
              <Lock className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Focus mode</span>
            </div>
            <div className="grid grid-cols-3 gap-1 rounded-lg bg-zinc-100 p-1 dark:bg-zinc-900">
              {(['off', 'deep-work', 'evening'] as FocusModeId[]).map((mode) => (
                <button
                  key={mode}
                  type="button"
                  onClick={() => onUpdateOs({ focusMode: mode })}
                  className={`rounded-md py-1.5 text-xs font-medium transition-colors ${
                    state.os.focusMode === mode
                      ? 'bg-white text-zinc-900 shadow-xs dark:bg-zinc-800 dark:text-zinc-100'
                      : 'text-zinc-600 dark:text-zinc-400'
                  }`}
                >
                  {mode === 'off' ? 'Off' : mode === 'deep-work' ? 'Deep Work' : 'Evening'}
                </button>
              ))}
            </div>
          </div>

          <button
            type="button"
            onClick={() => onUpdateOs({ textOnlyMode: !state.os.textOnlyMode })}
            className="flex w-full items-center justify-between rounded-xl border border-zinc-200 px-3 py-2.5 text-xs dark:border-zinc-800"
          >
            <span className="flex items-center gap-2 font-medium text-zinc-900 dark:text-zinc-100">
              <Type className="h-4 w-4 text-zinc-400" aria-hidden="true" />
              <span>Minimalist text-only home screen</span>
            </span>
            <span className="font-medium" style={{ color: state.os.textOnlyMode ? accent : undefined }}>
              {state.os.textOnlyMode ? 'Active' : 'Off'}
            </span>
          </button>

          {/* Local App Timers */}
          <div className="border-t border-zinc-200 pt-3 dark:border-zinc-800">
            <div className="mb-2 flex items-center gap-1.5 text-[11px] font-medium text-zinc-600 dark:text-zinc-400">
              <Clock className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Local daily app timers</span>
            </div>
            <div className="space-y-2 text-xs">
              {['browser', 'messages', 'music'].map((id) => {
                const app = APP_CATALOG.find((a) => a.id === id);
                if (!app) return null;
                const limit = state.os.appTimersMinutes[id] ?? 60;
                const used = state.os.appMinutesUsedToday[id] ?? 0;
                return (
                  <div key={id} className="flex items-center justify-between gap-2">
                    <span className="text-zinc-800 dark:text-zinc-200">
                      {app.label}{' '}
                      <span className="tabular-nums text-[10px] text-zinc-500">
                        {used}/{limit}m
                      </span>
                    </span>
                    <div className="flex items-center gap-1">
                      <button
                        type="button"
                        onClick={() =>
                          onUpdateOs({
                            appTimersMinutes: {
                              ...state.os.appTimersMinutes,
                              [id]: Math.max(10, limit - 15),
                            },
                          })
                        }
                        className="h-6 w-6 rounded border border-zinc-300 text-xs dark:border-zinc-700"
                      >
                        −
                      </button>
                      <button
                        type="button"
                        onClick={() =>
                          onUpdateOs({
                            appTimersMinutes: {
                              ...state.os.appTimersMinutes,
                              [id]: Math.min(240, limit + 15),
                            },
                          })
                        }
                        className="h-6 w-6 rounded border border-zinc-300 text-xs dark:border-zinc-700"
                      >
                        +
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        </div>
      </section>

      {/* Icon Packs & Adaptive Shapes */}
      <section className="rounded-2xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950/60">
        <div className="mb-3 flex items-center justify-between">
          <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
            Icon packs & shapes
          </h3>
          <Palette className="h-4 w-4 text-zinc-400" aria-hidden="true" />
        </div>

        <div className="space-y-1.5">
          {ICON_PACK_PRESETS.map((pack) => {
            const active = state.os.iconPackId === pack.id;
            return (
              <button
                key={pack.id}
                type="button"
                onClick={() => onUpdateOs({ iconPackId: pack.id as IconPackId })}
                className="flex w-full items-start justify-between rounded-xl border px-3 py-2 text-left transition-colors"
                style={
                  active
                    ? { borderColor: accent, backgroundColor: isDark ? 'rgba(255,255,255,0.04)' : 'rgba(24,24,27,0.03)' }
                    : { borderColor: isDark ? '#27272a' : '#e4e4e7' }
                }
              >
                <div className="min-w-0">
                  <div className="text-xs font-medium text-zinc-900 dark:text-zinc-100">
                    {pack.name} · <span className="font-normal text-zinc-500">{pack.vendor}</span>
                  </div>
                  <div className="text-[11px] text-zinc-500 dark:text-zinc-400">{pack.description}</div>
                </div>
                {active && <Check className="mt-0.5 h-3.5 w-3.5 shrink-0" style={{ color: accent }} aria-hidden="true" />}
              </button>
            );
          })}
        </div>

        <div className="mt-4">
          <div className="mb-1.5 text-[11px] font-medium text-zinc-600 dark:text-zinc-400">
            Adaptive mask shape
          </div>
          <div className="flex flex-wrap gap-1 rounded-lg bg-zinc-100 p-1 dark:bg-zinc-900">
            {(['squircle', 'rounded', 'circle', 'teardrop', 'hexagon'] as IconShape[]).map((shape) => (
              <button
                key={shape}
                type="button"
                onClick={() => onUpdateIconShape(shape)}
                className={`flex-1 rounded-md px-2 py-1 text-[11px] font-medium capitalize transition-colors ${
                  state.grid.iconShape === shape
                    ? 'bg-white text-zinc-900 shadow-xs dark:bg-zinc-800 dark:text-zinc-100'
                    : 'text-zinc-600 dark:text-zinc-400'
                }`}
              >
                {shape}
              </button>
            ))}
          </div>
        </div>
      </section>

      {/* >= 50 MB Release APK Packaging Planner */}
      <section className="rounded-2xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950/60">
        <div className="flex items-start justify-between gap-3">
          <div>
            <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
              Release APK budget (target &gt;= 50 MB)
            </h3>
            <p className="mt-0.5 text-[11px] text-zinc-500 dark:text-zinc-400">
              Original &amp; OFL-licensed assets only — zero dummy padding bytes.
            </p>
          </div>
          <Package className="h-4 w-4 shrink-0 text-zinc-400" aria-hidden="true" />
        </div>

        <div className="mt-3 flex items-baseline justify-between">
          <span className="font-display text-2xl font-semibold tabular-nums text-zinc-900 dark:text-zinc-50">
            {totalPackMb.toFixed(1)} MB
          </span>
          <span className={`text-xs font-medium ${meets50Mb ? 'text-emerald-600 dark:text-emerald-400' : 'text-amber-500'}`}>
            {meets50Mb ? 'Meets >= 50 MB target' : 'Below 50 MB target'}
          </span>
        </div>

        <div className="mt-3 divide-y divide-zinc-200 text-xs dark:divide-zinc-800">
          {RELEASE_ASSET_PACKS.map((pack) => {
            const enabled = state.os.enabledAssetPackIds.includes(pack.id);
            return (
              <button
                key={pack.id}
                type="button"
                onClick={() => toggleAssetPack(pack.id, pack.required)}
                className="flex w-full items-start justify-between gap-3 py-2.5 text-left"
              >
                <div className="min-w-0">
                  <div className="font-medium text-zinc-900 dark:text-zinc-100">
                    {pack.name} {pack.required && <span className="font-normal text-zinc-500">· required</span>}
                  </div>
                  <div className="truncate font-mono text-[10px] text-zinc-500">{pack.path}</div>
                  <div className="text-[10px] text-zinc-500">{pack.license}</div>
                </div>
                <div className="shrink-0 text-right tabular-nums">
                  <div className="font-medium text-zinc-900 dark:text-zinc-100">{pack.sizeMb.toFixed(1)} MB</div>
                  <div className="text-[10px] text-zinc-500">{enabled ? 'Included' : 'Excluded'}</div>
                </div>
              </button>
            );
          })}
        </div>

        <div className="mt-3 flex items-center justify-between gap-2 border-t border-zinc-200 pt-3 text-[11px] text-zinc-500 dark:border-zinc-800">
          <span className="flex items-center gap-1.5">
            <ShieldAlert className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
            <span>R8/ProGuard + env-var release signing ready in Kotlin blueprint.</span>
          </span>
          <button
            type="button"
            onClick={onOpenKotlinTab}
            className="shrink-0 font-medium underline underline-offset-2"
            style={{ color: accent }}
          >
            Inspect
          </button>
        </div>
      </section>

      {/* Acceptance Checklist */}
      <section className="rounded-2xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950/60">
        <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
          Phase 2 acceptance checks
        </h3>
        <div className="mt-3 space-y-2">
          {CHECK_ITEMS.map((item) => {
            const done = state.checks[item.key];
            return (
              <button
                key={item.key}
                type="button"
                onClick={() => onToggleCheck(item.key)}
                className="flex w-full items-start gap-2.5 rounded-xl border border-zinc-200 px-3 py-2 text-left transition-colors hover:bg-zinc-50 dark:border-zinc-800 dark:hover:bg-zinc-900/60"
              >
                <span
                  className="mt-0.5 flex h-4 w-4 shrink-0 items-center justify-center rounded border"
                  style={
                    done
                      ? { backgroundColor: accent, borderColor: accent, color: onAccent }
                      : { borderColor: isDark ? '#52525b' : '#a1a1aa' }
                  }
                >
                  {done && <Check className="h-3 w-3" strokeWidth={2.5} aria-hidden="true" />}
                </span>
                <span className="min-w-0">
                  <span className="block text-xs font-medium text-zinc-900 dark:text-zinc-100">
                    {item.label}
                  </span>
                  <span className="block text-[11px] text-zinc-500 dark:text-zinc-400">
                    {item.hint}
                  </span>
                </span>
              </button>
            );
          })}
        </div>
      </section>
    </div>
  );
}
