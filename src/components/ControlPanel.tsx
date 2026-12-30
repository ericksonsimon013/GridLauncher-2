import { useState } from 'react';
import { Check, Home, Layers, Palette, Smartphone, Type } from 'lucide-react';
import type {
  FontChoice,
  FontScaleMode,
  GridConfig,
  LauncherState,
  ThemeMode,
  WallpaperPreset,
  WallpaperTarget,
} from '../types/launcher';
import { WALLPAPER_PRESETS } from '../data/catalog';

interface ControlPanelProps {
  state: LauncherState;
  activeWallpaper: WallpaperPreset;
  onUpdateGrid: (patch: Partial<GridConfig>) => void;
  onUpdateOs: (patch: Partial<LauncherState['os']>) => void;
  onThemeChange: (theme: ThemeMode) => void;
  onWallpaperChange: (wallpaperId: string) => void;
  onToggleMaterialYou: () => void;
  onRequestDefaultLauncher: () => void;
}

const FONT_OPTIONS: { id: FontChoice; label: string }[] = [
  { id: 'dm-sans', label: 'DM Sans' },
  { id: 'plus-jakarta', label: 'Jakarta' },
  { id: 'system', label: 'System' },
  { id: 'jetbrains-mono', label: 'Mono' },
];

export function ControlPanel({
  state,
  activeWallpaper,
  onUpdateGrid,
  onUpdateOs,
  onThemeChange,
  onWallpaperChange,
  onToggleMaterialYou,
  onRequestDefaultLauncher,
}: ControlPanelProps) {
  const [wallpaperTarget, setWallpaperTarget] = useState<WallpaperTarget>('both');
  const isDark = state.theme === 'dark' || state.theme === 'amoled';
  const supportsMaterialYou = state.materialYouEnabled && state.os.simulatedApiLevel >= 31;
  const accent = supportsMaterialYou
    ? isDark
      ? activeWallpaper.palette.accentDark
      : activeWallpaper.palette.accentLight
    : isDark
    ? '#a1b4c4'
    : '#374151';
  const onAccent = supportsMaterialYou
    ? isDark
      ? activeWallpaper.palette.onAccentDark
      : activeWallpaper.palette.onAccentLight
    : isDark
    ? '#111827'
    : '#ffffff';

  return (
    <div className="space-y-6">
      {/* Default Launcher Action */}
      <section className="rounded-2xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950/60">
        <div className="flex items-start justify-between gap-4">
          <div>
            <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
              Default home app
            </h3>
            <p className="mt-1 text-xs leading-relaxed text-zinc-600 dark:text-zinc-400">
              Launch Android’s <span className="font-mono">CATEGORY_HOME</span> picker directly with one tap.
            </p>
          </div>
          <Home className="h-4 w-4 shrink-0 text-zinc-400" aria-hidden="true" />
        </div>
        <button
          type="button"
          onClick={onRequestDefaultLauncher}
          className="mt-4 flex h-10 w-full items-center justify-center gap-2 rounded-xl text-xs font-medium transition-opacity hover:opacity-90"
          style={
            state.isDefaultLauncher
              ? {
                  backgroundColor: isDark ? 'rgba(255,255,255,0.08)' : 'rgba(24,24,27,0.07)',
                  color: isDark ? '#f4f4f5' : '#18181b',
                }
              : {
                  backgroundColor: accent,
                  color: onAccent,
                }
          }
        >
          {state.isDefaultLauncher ? (
            <>
              <Check className="h-3.5 w-3.5" aria-hidden="true" />
              <span>GridLaunch is default home</span>
            </>
          ) : (
            <span>Open default launcher chooser</span>
          )}
        </button>
      </section>

      {/* Grid & Dock */}
      <section className="rounded-2xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950/60">
        <div className="mb-4 flex items-center justify-between">
          <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
            Grid and dock
          </h3>
          <Layers className="h-4 w-4 text-zinc-400" aria-hidden="true" />
        </div>

        <div className="space-y-4">
          <StepperRow
            label="Columns"
            hint="Phone baseline (auto-scales on tablet)"
            value={state.grid.columns}
            min={4}
            max={6}
            onChange={(columns) => onUpdateGrid({ columns })}
          />
          <StepperRow
            label="Rows"
            hint="Vertical home grid capacity"
            value={state.grid.rows}
            min={4}
            max={7}
            onChange={(rows) => onUpdateGrid({ rows })}
          />
          <StepperRow
            label="Dock slots"
            hint="Bottom-aligned pinned actions"
            value={state.grid.dockSize}
            min={3}
            max={6}
            onChange={(dockSize) => onUpdateGrid({ dockSize })}
          />

          <div className="border-t border-zinc-200 pt-4 dark:border-zinc-800">
            <div className="mb-2 text-xs font-medium text-zinc-700 dark:text-zinc-300">
              Icon geometry
            </div>
            <div className="flex flex-wrap gap-1 rounded-lg bg-zinc-100 p-1 dark:bg-zinc-900">
              {(['squircle', 'rounded', 'circle', 'teardrop', 'hexagon'] as const).map((shape) => (
                <button
                  key={shape}
                  type="button"
                  onClick={() => onUpdateGrid({ iconShape: shape })}
                  className={`flex-1 rounded-md px-2 py-1.5 text-[11px] font-medium capitalize transition-colors ${
                    state.grid.iconShape === shape
                      ? 'bg-white text-zinc-900 shadow-xs dark:bg-zinc-800 dark:text-zinc-100'
                      : 'text-zinc-600 hover:text-zinc-900 dark:text-zinc-400 dark:hover:text-zinc-100'
                  }`}
                >
                  {shape}
                </button>
              ))}
            </div>
          </div>

          <div className="space-y-2.5 border-t border-zinc-200 pt-4 dark:border-zinc-800">
            <ToggleLine
              label="Home icon labels"
              checked={state.grid.showLabels}
              onToggle={() => onUpdateGrid({ showLabels: !state.grid.showLabels })}
              accent={accent}
            />
            <ToggleLine
              label="Dock icon labels"
              checked={state.grid.showDockLabels}
              onToggle={() => onUpdateGrid({ showDockLabels: !state.grid.showDockLabels })}
              accent={accent}
            />
          </div>
        </div>
      </section>

      {/* Typography & Font Choices */}
      <section className="rounded-2xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950/60">
        <div className="mb-4 flex items-center justify-between">
          <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
            Typography
          </h3>
          <Type className="h-4 w-4 text-zinc-400" aria-hidden="true" />
        </div>

        <div className="space-y-3">
          <div>
            <div className="mb-1.5 text-xs font-medium text-zinc-700 dark:text-zinc-300">
              Launcher typeface
            </div>
            <div className="grid grid-cols-2 gap-1 rounded-lg bg-zinc-100 p-1 dark:bg-zinc-900">
              {FONT_OPTIONS.map((font) => (
                <button
                  key={font.id}
                  type="button"
                  onClick={() => onUpdateGrid({ fontFamily: font.id })}
                  className={`rounded-md py-1.5 text-xs font-medium transition-colors ${
                    state.grid.fontFamily === font.id
                      ? 'bg-white text-zinc-900 shadow-xs dark:bg-zinc-800 dark:text-zinc-100'
                      : 'text-zinc-600 dark:text-zinc-400'
                  }`}
                >
                  {font.label}
                </button>
              ))}
            </div>
          </div>

          <div>
            <div className="mb-1.5 text-xs font-medium text-zinc-700 dark:text-zinc-300">
              Text scale
            </div>
            <div className="grid grid-cols-3 gap-1 rounded-lg bg-zinc-100 p-1 dark:bg-zinc-900">
              {(['compact', 'default', 'large'] as FontScaleMode[]).map((scale) => (
                <button
                  key={scale}
                  type="button"
                  onClick={() => onUpdateGrid({ fontScale: scale })}
                  className={`rounded-md py-1.5 text-xs font-medium capitalize transition-colors ${
                    state.grid.fontScale === scale
                      ? 'bg-white text-zinc-900 shadow-xs dark:bg-zinc-800 dark:text-zinc-100'
                      : 'text-zinc-600 dark:text-zinc-400'
                  }`}
                >
                  {scale}
                </button>
              ))}
            </div>
          </div>
        </div>
      </section>

      {/* One-Handed Ergonomics, Nav Bar & Battery */}
      <section className="rounded-2xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950/60">
        <div className="mb-4 flex items-center justify-between">
          <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
            Ergonomics & system nav
          </h3>
          <Smartphone className="h-4 w-4 text-zinc-400" aria-hidden="true" />
        </div>

        <div className="space-y-4">
          <div>
            <div className="mb-1.5 text-xs font-medium text-zinc-700 dark:text-zinc-300">
              Search bar position
            </div>
            <div className="grid grid-cols-2 gap-1 rounded-lg bg-zinc-100 p-1 dark:bg-zinc-900">
              {(['bottom', 'top'] as const).map((pos) => (
                <button
                  key={pos}
                  type="button"
                  onClick={() => onUpdateOs({ searchBarPosition: pos })}
                  className={`rounded-md py-1.5 text-xs font-medium capitalize transition-colors ${
                    state.os.searchBarPosition === pos
                      ? 'bg-white text-zinc-900 shadow-xs dark:bg-zinc-800 dark:text-zinc-100'
                      : 'text-zinc-600 dark:text-zinc-400'
                  }`}
                >
                  {pos === 'bottom' ? 'Bottom (thumb zone)' : 'Top'}
                </button>
              ))}
            </div>
          </div>

          <div>
            <div className="mb-1.5 text-xs font-medium text-zinc-700 dark:text-zinc-300">
              Navigation style
            </div>
            <div className="grid grid-cols-2 gap-1 rounded-lg bg-zinc-100 p-1 dark:bg-zinc-900">
              {(['gesture', 'buttons'] as const).map((mode) => (
                <button
                  key={mode}
                  type="button"
                  onClick={() => onUpdateOs({ navBarMode: mode })}
                  className={`rounded-md py-1.5 text-xs font-medium transition-colors ${
                    state.os.navBarMode === mode
                      ? 'bg-white text-zinc-900 shadow-xs dark:bg-zinc-800 dark:text-zinc-100'
                      : 'text-zinc-600 dark:text-zinc-400'
                  }`}
                >
                  {mode === 'gesture' ? 'Gesture pill' : '3-button bar'}
                </button>
              ))}
            </div>
          </div>

          <div className="space-y-2.5 border-t border-zinc-200 pt-3 dark:border-zinc-800">
            <ToggleLine
              label="Low-End / Performance Mode"
              checked={state.os.lowEndPerformanceMode}
              onToggle={() =>
                onUpdateOs({
                  lowEndPerformanceMode: !state.os.lowEndPerformanceMode,
                  ...(!state.os.lowEndPerformanceMode ? { useRealtimeBlur: false } : {}),
                })
              }
              accent={accent}
            />
            <ToggleLine
              label="Real-time GPU blur (off = scrims)"
              checked={state.os.useRealtimeBlur && !state.os.lowEndPerformanceMode}
              onToggle={() =>
                onUpdateOs({
                  useRealtimeBlur: !state.os.useRealtimeBlur,
                  ...(!state.os.useRealtimeBlur ? { lowEndPerformanceMode: false } : {}),
                })
              }
              accent={accent}
            />
            <ToggleLine
              label="Reduced motion / battery saver"
              checked={state.os.reducedMotion}
              onToggle={() => onUpdateOs({ reducedMotion: !state.os.reducedMotion })}
              accent={accent}
            />
            <p className="text-[10px] leading-snug text-zinc-500">
              Tuned for 3 GB RAM / 720×1600 HD+ (e.g. Nokia 2.4). Solid translucent scrims avoid heavy RenderEffect GPU blur so active RAM stays well under 80 MB PSS.
            </p>
          </div>
        </div>
      </section>

      {/* Theme & Material You */}
      <section className="rounded-2xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950/60">
        <div className="mb-4 flex items-center justify-between">
          <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
            Theme and Material You
          </h3>
          <Palette className="h-4 w-4 text-zinc-400" aria-hidden="true" />
        </div>

        <div className="grid grid-cols-3 gap-1 rounded-lg bg-zinc-100 p-1 dark:bg-zinc-900">
          {(['dark', 'light', 'amoled'] as ThemeMode[]).map((mode) => (
            <button
              key={mode}
              type="button"
              onClick={() => onThemeChange(mode)}
              className={`rounded-md py-1.5 text-xs font-medium transition-colors ${
                state.theme === mode
                  ? 'bg-white text-zinc-900 shadow-xs dark:bg-zinc-800 dark:text-zinc-100'
                  : 'text-zinc-600 hover:text-zinc-900 dark:text-zinc-400 dark:hover:text-zinc-100'
              }`}
            >
              {mode === 'amoled' ? 'AMOLED' : mode === 'dark' ? 'Dark' : 'Light'}
            </button>
          ))}
        </div>

        <div className="mt-4 space-y-2.5">
          <ToggleLine
            label="Match wallpaper palette (API 31+)"
            checked={state.materialYouEnabled}
            onToggle={onToggleMaterialYou}
            accent={accent}
          />
          <div className="flex items-center justify-between gap-2 text-[11px]">
            <span className="text-zinc-500 dark:text-zinc-400">API level preview</span>
            <div className="flex items-center gap-0.5 rounded-lg bg-zinc-100 p-0.5 dark:bg-zinc-900">
              {([29, 30, 31, 35] as const).map((api) => (
                <button
                  key={api}
                  type="button"
                  onClick={() => onUpdateOs({ simulatedApiLevel: api })}
                  className={`rounded-md px-2 py-0.5 text-[10px] font-medium transition-colors ${
                    state.os.simulatedApiLevel === api
                      ? 'bg-white text-zinc-900 shadow-xs dark:bg-zinc-800 dark:text-zinc-100'
                      : 'text-zinc-500 dark:text-zinc-400'
                  }`}
                >
                  {api === 29 ? '10' : api === 30 ? '11' : api === 31 ? '12' : '15'}
                </button>
              ))}
            </div>
          </div>
          {state.os.simulatedApiLevel < 31 && (
            <p className="text-[10px] text-amber-600 dark:text-amber-400">
              Android {state.os.simulatedApiLevel === 29 ? '10 (API 29)' : '11 (API 30)'}: using safe static fallback theme.
            </p>
          )}
        </div>

        <div className="mt-4 space-y-2">
          <div className="grid grid-cols-3 gap-1 rounded-lg bg-zinc-100 p-0.5 text-[10px] font-medium dark:bg-zinc-900">
            {(
              [
                { id: 'home', label: 'Home' },
                { id: 'lock', label: 'Lock' },
                { id: 'both', label: 'Both' },
              ] as { id: WallpaperTarget; label: string }[]
            ).map((opt) => (
              <button
                key={opt.id}
                type="button"
                onClick={() => setWallpaperTarget(opt.id)}
                className={`rounded-md py-1 transition-colors ${
                  wallpaperTarget === opt.id
                    ? 'bg-white text-zinc-900 shadow-xs dark:bg-zinc-800 dark:text-zinc-100'
                    : 'text-zinc-500 dark:text-zinc-400'
                }`}
              >
                {opt.label}
              </button>
            ))}
          </div>
          <div className="grid grid-cols-5 gap-2">
            {WALLPAPER_PRESETS.map((wp) => {
              const isHome = wp.id === state.wallpaperId;
              const isLock = wp.id === state.os.lockWallpaperId;
              const active =
                wallpaperTarget === 'home'
                  ? isHome
                  : wallpaperTarget === 'lock'
                  ? isLock
                  : isHome && isLock;
              return (
                <button
                  key={wp.id}
                  type="button"
                  onClick={() => {
                    if (wallpaperTarget === 'home' || wallpaperTarget === 'both') {
                      onWallpaperChange(wp.id);
                    }
                    if (wallpaperTarget === 'lock' || wallpaperTarget === 'both') {
                      onUpdateOs({ lockWallpaperId: wp.id, customLockWallpaperSrc: null });
                    }
                  }}
                  title={`${wp.name} — apply to ${wallpaperTarget}`}
                  aria-label={`Set ${wp.name} wallpaper for ${wallpaperTarget}`}
                  className={`group relative aspect-[9/14] overflow-hidden rounded-xl border transition-all ${
                    active
                      ? 'ring-2 ring-offset-2 ring-offset-white dark:ring-offset-zinc-950'
                      : 'border-zinc-300 opacity-85 hover:opacity-100 dark:border-zinc-700'
                  }`}
                  style={active ? { borderColor: accent, outlineColor: accent } : undefined}
                >
                  {wp.src ? (
                    <img
                      src={wp.src}
                      alt={wp.name}
                      referrerPolicy="no-referrer"
                      className="h-full w-full object-cover"
                    />
                  ) : (
                    <div className="flex h-full w-full items-center justify-center bg-black text-[9px] font-medium text-zinc-400">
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
                      className="absolute bottom-1 right-1 flex h-4 w-4 items-center justify-center rounded-full shadow-xs"
                      style={{ backgroundColor: accent, color: onAccent }}
                    >
                      <Check className="h-2.5 w-2.5" strokeWidth={2.5} aria-hidden="true" />
                    </span>
                  )}
                </button>
              );
            })}
          </div>
          <div className="flex items-center justify-between text-[10px] text-zinc-500">
            <span>Lock wallpaper (FLAG_LOCK)</span>
            <span className="font-medium text-zinc-700 dark:text-zinc-300">
              {WALLPAPER_PRESETS.find((w) => w.id === state.os.lockWallpaperId)?.name ?? 'Custom'}
            </span>
          </div>
        </div>

        <div className="mt-4 space-y-1.5 border-t border-zinc-200 pt-3 text-[11px] dark:border-zinc-800">
          <div className="flex items-center justify-between text-zinc-600 dark:text-zinc-400">
            <span>Active palette</span>
            <span className="font-medium text-zinc-900 dark:text-zinc-100">
              {activeWallpaper.name} · {activeWallpaper.palette.label}
            </span>
          </div>
          <div className="flex items-center justify-between text-zinc-500">
            <span>Accent hook</span>
            <span className="font-mono text-[10px]">{activeWallpaper.palette.systemAccent1Ref}</span>
          </div>
          <div className="flex items-center justify-between text-zinc-500">
            <span>Neutral hook</span>
            <span className="font-mono text-[10px]">{activeWallpaper.palette.systemNeutral1Ref}</span>
          </div>
        </div>
      </section>
    </div>
  );
}

function StepperRow({
  label,
  hint,
  value,
  min,
  max,
  onChange,
}: {
  label: string;
  hint: string;
  value: number;
  min: number;
  max: number;
  onChange: (next: number) => void;
}) {
  return (
    <div className="flex items-center justify-between gap-3">
      <div className="min-w-0">
        <div className="text-xs font-medium text-zinc-900 dark:text-zinc-100">{label}</div>
        <div className="truncate text-[11px] text-zinc-500 dark:text-zinc-400">{hint}</div>
      </div>
      <div className="flex shrink-0 items-center gap-1 rounded-lg border border-zinc-200 p-0.5 dark:border-zinc-800">
        <button
          type="button"
          onClick={() => onChange(Math.max(min, value - 1))}
          disabled={value <= min}
          aria-label={`Decrease ${label}`}
          className="flex h-7 w-7 items-center justify-center rounded-md text-sm font-medium text-zinc-700 hover:bg-zinc-100 disabled:opacity-35 dark:text-zinc-300 dark:hover:bg-zinc-800"
        >
          −
        </button>
        <span className="w-6 text-center text-xs font-semibold tabular-nums text-zinc-900 dark:text-zinc-100">
          {value}
        </span>
        <button
          type="button"
          onClick={() => onChange(Math.min(max, value + 1))}
          disabled={value >= max}
          aria-label={`Increase ${label}`}
          className="flex h-7 w-7 items-center justify-center rounded-md text-sm font-medium text-zinc-700 hover:bg-zinc-100 disabled:opacity-35 dark:text-zinc-300 dark:hover:bg-zinc-800"
        >
          +
        </button>
      </div>
    </div>
  );
}

function ToggleLine({
  label,
  checked,
  onToggle,
  accent,
}: {
  label: string;
  checked: boolean;
  onToggle: () => void;
  accent: string;
}) {
  return (
    <button
      type="button"
      onClick={onToggle}
      role="switch"
      aria-checked={checked}
      className="flex w-full items-center justify-between gap-3 py-0.5 text-left"
    >
      <span className="text-xs text-zinc-700 dark:text-zinc-300">{label}</span>
      <span
        className={`relative h-5 w-9 shrink-0 rounded-full transition-colors ${
          checked ? '' : 'bg-zinc-300 dark:bg-zinc-700'
        }`}
        style={checked ? { backgroundColor: accent } : undefined}
      >
        <span
          className={`absolute top-0.5 h-4 w-4 rounded-full bg-white shadow-xs transition-transform ${
            checked ? 'translate-x-4' : 'translate-x-0.5'
          }`}
        />
      </span>
    </button>
  );
}
