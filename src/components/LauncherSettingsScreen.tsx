import { useRef, useState } from 'react';
import {
  ArrowLeft,
  Bell,
  Download,
  EyeOff,
  Grid,
  Hand,
  Info,
  Layers,
  Palette,
  RefreshCw,
  RotateCcw,
  Search,
  Shield,
  SlidersHorizontal,
  Sparkles,
  Trash2,
  Upload,
} from 'lucide-react';
import type {
  AnimationSpeedMode,
  BadgeStyleMode,
  DrawerSortMode,
  DrawerStyleMode,
  FontChoice,
  GridConfig,
  HomeButtonAction,
  IconPackId,
  IconShape,
  IconSizeMode,
  IconSwipeAction,
  LabelColorMode,
  LauncherState,
  LeftScreenMode,
  LockAccentPreset,
  LockBgStyle,
  LockBiometricLayout,
  LockKeypadStyle,
  ThemeMode,
} from '../types/launcher';
import { APP_CATALOG, ICON_PACK_PRESETS } from '../data/catalog';

interface LauncherSettingsScreenProps {
  state: LauncherState;
  isDark: boolean;
  accentColor: string;
  onAccent: string;
  onBackHome: () => void;
  onUpdateGrid: (patch: Partial<GridConfig>) => void;
  onUpdateOs: (patch: Partial<LauncherState['os']>) => void;
  onThemeChange: (theme: ThemeMode) => void;
  onToggleMaterialYou: () => void;
  onChangeSort: (sort: DrawerSortMode) => void;
  onToggleCategoryGrouping: () => void;
  onToggleHideBloatware: () => void;
  onOpenHiddenDrawer: () => void;
  onOpenDefaultChooser: () => void;
  onRequestAccessibilityEnable: () => void;
  onToggleContactsPermission: () => void;
  onOpenPermissionsGuide: () => void;
  onExportJson: () => void;
  onImportJsonText: (raw: string) => void;
  onRestoreUninstalled: () => void;
  onClearIconCache: () => void;
  onOpenSystemLockSettings: () => void;
  onOpenWallpaperPicker: () => void;
  onEditControlPanel: () => void;
  onRestartLauncher: () => void;
}

type SettingsCategory =
  | 'all'
  | 'layout'
  | 'drawer'
  | 'look'
  | 'widgets'
  | 'gestures'
  | 'privacy';

export function LauncherSettingsScreen({
  state,
  isDark,
  accentColor,
  onAccent,
  onBackHome,
  onUpdateGrid,
  onUpdateOs,
  onThemeChange,
  onToggleMaterialYou,
  onChangeSort,
  onToggleCategoryGrouping,
  onToggleHideBloatware,
  onOpenHiddenDrawer,
  onOpenDefaultChooser,
  onRequestAccessibilityEnable,
  onToggleContactsPermission,
  onOpenPermissionsGuide,
  onExportJson,
  onImportJsonText,
  onRestoreUninstalled,
  onClearIconCache,
  onOpenSystemLockSettings,
  onOpenWallpaperPicker,
  onEditControlPanel,
  onRestartLauncher,
}: LauncherSettingsScreenProps) {
  const fileRef = useRef<HTMLInputElement | null>(null);
  const [activeCategory, setActiveCategory] = useState<SettingsCategory>('all');
  const [notifDisclosureOpen, setNotifDisclosureOpen] = useState(false);

  const sectionCard = `rounded-2xl border p-3.5 space-y-3 ${
    isDark ? 'border-zinc-800 bg-zinc-900/75' : 'border-zinc-200 bg-white'
  }`;

  const mutedText = isDark ? 'text-zinc-400' : 'text-zinc-500';
  const headingText = isDark ? 'text-zinc-100' : 'text-zinc-900';

  const handleFilePick = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') onImportJsonText(reader.result);
    };
    reader.readAsText(file);
    e.target.value = '';
  };

  const handleRequestNotificationToggle = () => {
    if (state.os.notificationListenerEnabled) {
      onUpdateOs({ notificationListenerEnabled: false });
    } else {
      setNotifDisclosureOpen(true);
    }
  };

  const showSection = (id: Exclude<SettingsCategory, 'all'>) =>
    activeCategory === 'all' || activeCategory === id;

  const useBlur = state.os.useRealtimeBlur && !state.os.lowEndPerformanceMode && !state.os.reducedMotion;

  return (
    <div
      className={`animate-sheet-in relative z-20 flex min-h-0 flex-1 flex-col ${useBlur ? 'backdrop-blur-xl' : ''}`}
      style={{
        backgroundColor:
          state.theme === 'amoled'
            ? '#000000'
            : isDark
            ? 'rgba(15, 16, 19, 0.98)'
            : 'rgba(246, 245, 242, 0.98)',
      }}
    >
      {/* Top Bar */}
      <div className="shrink-0 border-b border-zinc-200/80 px-4 pb-2.5 pt-2 dark:border-zinc-800/80">
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onBackHome}
              aria-label="Back to home"
              className={`flex h-8 w-8 items-center justify-center rounded-lg ${
                isDark ? 'text-zinc-300 hover:bg-zinc-800' : 'text-zinc-700 hover:bg-zinc-200/70'
              }`}
            >
              <ArrowLeft className="h-4 w-4" aria-hidden="true" />
            </button>
            <div>
              <h3 className={`font-display text-sm font-semibold ${headingText}`}>
                Launcher settings
              </h3>
              <p className={`text-[10px] ${mutedText}`}>DataStore / Room local · Instant apply</p>
            </div>
          </div>
          <button
            type="button"
            onClick={onOpenPermissionsGuide}
            className="rounded-lg border px-2.5 py-1 text-[10px] font-medium"
            style={{ borderColor: accentColor, color: accentColor }}
          >
            Onboarding
          </button>
        </div>

        {/* Category Jump Tabs */}
        <div className="no-scrollbar mt-2.5 flex items-center gap-1 overflow-x-auto pb-0.5 text-[10px] font-medium">
          {(
            [
              { id: 'all', label: 'All' },
              { id: 'layout', label: 'Layout' },
              { id: 'drawer', label: 'Drawer' },
              { id: 'look', label: 'Look' },
              { id: 'widgets', label: 'Widgets' },
              { id: 'gestures', label: 'Gestures' },
              { id: 'privacy', label: 'Privacy' },
            ] as { id: SettingsCategory; label: string }[]
          ).map((c) => {
            const active = activeCategory === c.id;
            return (
              <button
                key={c.id}
                type="button"
                onClick={() => setActiveCategory(c.id)}
                className="shrink-0 whitespace-nowrap rounded-lg px-2.5 py-1 transition-colors"
                style={
                  active
                    ? { backgroundColor: accentColor, color: onAccent }
                    : {
                        backgroundColor: isDark ? 'rgba(255,255,255,0.06)' : 'rgba(24,24,27,0.06)',
                        color: isDark ? '#d4d4d8' : '#3f3f46',
                      }
                }
              >
                {c.label}
              </button>
            );
          })}
        </div>
      </div>

      {/* Scrollable Sections */}
      <div className="thin-scroll flex-1 space-y-3.5 overflow-y-auto px-4 pb-6 pt-3.5 text-xs">
        {/* 1. LAYOUT & HOME SCREEN */}
        {showSection('layout') && (
          <section className={sectionCard}>
            <SectionHeader icon={Grid} title="Layout & home screen" accent={accentColor} headingClass={headingText} />

            <SubLabel text="Grid & spacing" mutedClass={mutedText} />
            <div className="grid grid-cols-2 gap-2">
              <MiniStepper label="Columns" value={state.grid.columns} min={4} max={6} isDark={isDark} onChange={(columns) => onUpdateGrid({ columns })} />
              <MiniStepper label="Rows" value={state.grid.rows} min={4} max={7} isDark={isDark} onChange={(rows) => onUpdateGrid({ rows })} />
            </div>
            <MiniSlider
              label="Icon padding"
              value={state.grid.iconPadding}
              min={4}
              max={16}
              unit="px"
              accent={accentColor}
              mutedClass={mutedText}
              onChange={(iconPadding) => onUpdateGrid({ iconPadding })}
            />
            <ToggleRow
              label="Subgrid half-cell positioning"
              checked={state.grid.subgridEnabled}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateGrid({ subgridEnabled: !state.grid.subgridEnabled })}
            />

            <SubLabel text="Dock controls" mutedClass={mutedText} />
            <ToggleRow
              label="Show dock"
              checked={state.os.dockVisible}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateOs({ dockVisible: !state.os.dockVisible })}
            />
            <MiniStepper
              label="Dock icon count"
              value={state.grid.dockSize}
              min={3}
              max={6}
              isDark={isDark}
              onChange={(dockSize) => onUpdateGrid({ dockSize })}
            />
            <ToggleRow
              label="Multi-page dock scrolling"
              checked={state.os.dockScrollablePages}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateOs({ dockScrollablePages: !state.os.dockScrollablePages })}
            />
            <MiniSlider
              label="Dock blur / opacity"
              value={state.os.dockOpacity}
              min={0}
              max={100}
              unit="%"
              accent={accentColor}
              mutedClass={mutedText}
              onChange={(dockOpacity) => onUpdateOs({ dockOpacity })}
            />

            <SubLabel text="Wallpaper & scrolling" mutedClass={mutedText} />
            <ToggleRow
              label="Wallpaper parallax scrolling"
              checked={state.os.wallpaperParallax}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateOs({ wallpaperParallax: !state.os.wallpaperParallax })}
            />
            <ToggleRow
              label="Lock layout (prevent accidental drags)"
              checked={state.os.lockLayout}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateOs({ lockLayout: !state.os.lockLayout })}
            />
            <ToggleRow
              label="Infinite page looping"
              checked={state.os.infinitePageLoop}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateOs({ infinitePageLoop: !state.os.infinitePageLoop })}
            />

            <SubLabel text="Status & navigation bars" mutedClass={mutedText} />
            <ToggleRow
              label="Show top status bar"
              checked={state.os.showStatusBar}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateOs({ showStatusBar: !state.os.showStatusBar })}
            />
            <ToggleRow
              label="Force dark icons on light wallpapers"
              checked={state.os.forceDarkStatusIcons}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateOs({ forceDarkStatusIcons: !state.os.forceDarkStatusIcons })}
            />
            <MiniSlider
              label="Bottom gesture bar padding"
              value={state.os.gestureBarPadding}
              min={0}
              max={16}
              unit="px"
              accent={accentColor}
              mutedClass={mutedText}
              onChange={(gestureBarPadding) => onUpdateOs({ gestureBarPadding })}
            />
          </section>
        )}

        {/* 2. APP DRAWER & SEARCH */}
        {showSection('drawer') && (
          <section className={sectionCard}>
            <SectionHeader icon={Search} title="App drawer & search" accent={accentColor} headingClass={headingText} />

            <SubLabel text="Drawer style" mutedClass={mutedText} />
            <Segmented<DrawerStyleMode>
              value={state.os.drawerStyle}
              isDark={isDark}
              options={[
                { id: 'vertical', label: 'Vertical' },
                { id: 'horizontal', label: 'Pages' },
                { id: 'tabs', label: 'Tabs' },
              ]}
              onChange={(drawerStyle) => onUpdateOs({ drawerStyle })}
            />
            <MiniSlider
              label="Drawer background opacity"
              value={state.os.drawerOpacity}
              min={55}
              max={100}
              unit="%"
              accent={accentColor}
              mutedClass={mutedText}
              onChange={(drawerOpacity) => onUpdateOs({ drawerOpacity })}
            />

            <SubLabel text="App management" mutedClass={mutedText} />
            <div className="flex items-center justify-between gap-2">
              <span className={headingText}>Sort order</span>
              <Segmented<DrawerSortMode>
                value={state.drawerSort}
                isDark={isDark}
                options={[
                  { id: 'alpha', label: 'A–Z' },
                  { id: 'recent', label: 'Recent' },
                  { id: 'usage', label: 'Usage' },
                ]}
                onChange={onChangeSort}
              />
            </div>
            <ToggleRow label="Hide bloatware" checked={state.hideBloatware} accent={accentColor} headingClass={headingText} onToggle={onToggleHideBloatware} />
            <ToggleRow
              label="Pin favorites to top"
              checked={state.os.pinFavoritesTop}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateOs({ pinFavoritesTop: !state.os.pinFavoritesTop })}
            />
            <ToggleRow
              label="Auto smart categories"
              checked={state.groupByCategory}
              accent={accentColor}
              headingClass={headingText}
              onToggle={onToggleCategoryGrouping}
            />
            <button
              type="button"
              onClick={onOpenHiddenDrawer}
              className={`flex w-full items-center justify-between rounded-lg border px-2.5 py-2 ${
                isDark ? 'border-zinc-800 hover:bg-zinc-800/60' : 'border-zinc-200 hover:bg-zinc-50'
              }`}
            >
              <span className="inline-flex items-center gap-1.5">
                <EyeOff className="h-3.5 w-3.5" aria-hidden="true" />
                <span>Hidden apps & folders</span>
              </span>
              <span className={`tabular-nums ${mutedText}`}>{state.hiddenAppIds.length} hidden</span>
            </button>

            <SubLabel text="Universal search" mutedClass={mutedText} />
            <ToggleRow
              label="Index apps"
              checked={state.os.searchAppsEnabled}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateOs({ searchAppsEnabled: !state.os.searchAppsEnabled })}
            />
            <ToggleRow
              label="Index contacts (opt-in)"
              checked={state.contactsPermissionGranted}
              accent={accentColor}
              headingClass={headingText}
              onToggle={onToggleContactsPermission}
            />
            <ToggleRow
              label="Index local files"
              checked={state.os.searchFilesEnabled}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateOs({ searchFilesEnabled: !state.os.searchFilesEnabled })}
            />
            <ToggleRow
              label="Web shortcuts (offline URI)"
              checked={state.os.searchWebShortcutsEnabled}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() =>
                onUpdateOs({ searchWebShortcutsEnabled: !state.os.searchWebShortcutsEnabled })
              }
            />
            <ToggleRow
              label="Auto-open keyboard with drawer"
              checked={state.os.autoOpenKeyboardWithDrawer}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() =>
                onUpdateOs({ autoOpenKeyboardWithDrawer: !state.os.autoOpenKeyboardWithDrawer })
              }
            />
          </section>
        )}

        {/* 3. LOOK, ICONS & TYPOGRAPHY */}
        {showSection('look') && (
          <section className={sectionCard}>
            <SectionHeader icon={Palette} title="Look, icons & typography" accent={accentColor} headingClass={headingText} />

            <SubLabel text="Icon packs & shapes" mutedClass={mutedText} />
            <select
              value={state.os.iconPackId}
              onChange={(e) => onUpdateOs({ iconPackId: e.target.value as IconPackId })}
              className={`h-8 w-full rounded-lg border px-2 text-[11px] ${
                isDark ? 'border-zinc-700 bg-zinc-950 text-zinc-100' : 'border-zinc-300 bg-zinc-50 text-zinc-900'
              }`}
            >
              {ICON_PACK_PRESETS.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name}
                </option>
              ))}
            </select>
            <div className="flex flex-wrap gap-1">
              {(['squircle', 'rounded', 'circle', 'teardrop', 'hexagon'] as IconShape[]).map((sh) => (
                <button
                  key={sh}
                  type="button"
                  onClick={() => onUpdateGrid({ iconShape: sh })}
                  className="rounded-md border px-2 py-0.5 text-[10px] capitalize"
                  style={
                    state.grid.iconShape === sh
                      ? { borderColor: accentColor, color: accentColor }
                      : { borderColor: isDark ? '#3f3f46' : '#d4d4d8', color: isDark ? '#a1a1aa' : '#52525b' }
                  }
                >
                  {sh}
                </button>
              ))}
            </div>
            <Segmented<IconSizeMode>
              value={state.grid.iconSize}
              isDark={isDark}
              options={[
                { id: 'sm', label: 'Small' },
                { id: 'md', label: 'Medium' },
                { id: 'lg', label: 'Large' },
              ]}
              onChange={(iconSize) => onUpdateGrid({ iconSize })}
            />
            <ToggleRow
              label="Icon size normalization"
              checked={state.grid.iconNormalization}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateGrid({ iconNormalization: !state.grid.iconNormalization })}
            />
            <ToggleRow
              label="Material You dynamic tinting"
              checked={state.materialYouEnabled}
              accent={accentColor}
              headingClass={headingText}
              onToggle={onToggleMaterialYou}
            />

            <SubLabel text="Labels & fonts" mutedClass={mutedText} />
            <ToggleRow
              label="Show app labels"
              checked={state.grid.showLabels}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateGrid({ showLabels: !state.grid.showLabels })}
            />
            <div className="flex items-center justify-between gap-2">
              <span className={headingText}>Label size</span>
              <Segmented<'sm' | 'md' | 'lg'>
                value={state.grid.labelSize}
                isDark={isDark}
                options={[
                  { id: 'sm', label: 'S' },
                  { id: 'md', label: 'M' },
                  { id: 'lg', label: 'L' },
                ]}
                onChange={(labelSize) => onUpdateGrid({ labelSize })}
              />
            </div>
            <div className="flex items-center justify-between gap-2">
              <span className={headingText}>Label color</span>
              <Segmented<LabelColorMode>
                value={state.grid.labelColorMode}
                isDark={isDark}
                options={[
                  { id: 'auto', label: 'Auto' },
                  { id: 'white', label: 'Light' },
                  { id: 'dark', label: 'Dark' },
                  { id: 'accent', label: 'Tint' },
                ]}
                onChange={(labelColorMode) => onUpdateGrid({ labelColorMode })}
              />
            </div>
            <ToggleRow
              label="Label shadow"
              checked={state.grid.labelShadow}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateGrid({ labelShadow: !state.grid.labelShadow })}
            />
            <ToggleRow
              label="Single-line truncation"
              checked={state.grid.labelSingleLine}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateGrid({ labelSingleLine: !state.grid.labelSingleLine })}
            />
            <div className="grid grid-cols-2 gap-1">
              {(
                [
                  { id: 'dm-sans', label: 'DM Sans' },
                  { id: 'plus-jakarta', label: 'Plus Jakarta' },
                  { id: 'system', label: 'System UI' },
                  { id: 'jetbrains-mono', label: 'JetBrains Mono' },
                ] as { id: FontChoice; label: string }[]
              ).map((f) => (
                <button
                  key={f.id}
                  type="button"
                  onClick={() => onUpdateGrid({ fontFamily: f.id })}
                  className="rounded-lg border px-2 py-1 text-[10px] font-medium"
                  style={
                    state.grid.fontFamily === f.id
                      ? { borderColor: accentColor, color: accentColor }
                      : { borderColor: isDark ? '#3f3f46' : '#d4d4d8', color: isDark ? '#a1a1aa' : '#52525b' }
                  }
                >
                  {f.label}
                </button>
              ))}
            </div>

            <SubLabel text="Theme mode" mutedClass={mutedText} />
            <Segmented<ThemeMode>
              value={state.theme}
              isDark={isDark}
              options={[
                { id: 'light', label: 'Light' },
                { id: 'dark', label: 'Dark' },
                { id: 'amoled', label: 'AMOLED' },
              ]}
              onChange={onThemeChange}
            />
            <ToggleRow
              label="Follow system / sunset schedule"
              checked={state.os.themeAutoSchedule}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateOs({ themeAutoSchedule: !state.os.themeAutoSchedule })}
            />
          </section>
        )}

        {/* 4. WIDGETS & BADGES */}
        {showSection('widgets') && (
          <section className={sectionCard}>
            <SectionHeader icon={Layers} title="Widgets & badges" accent={accentColor} headingClass={headingText} />

            <SubLabel text="Widget behavior" mutedClass={mutedText} />
            <ToggleRow
              label="Allow resizing down to 1×1"
              checked={state.os.allowWidget1x1}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateOs({ allowWidget1x1: !state.os.allowWidget1x1 })}
            />
            <ToggleRow
              label="Enable overlapping widgets"
              checked={state.os.allowWidgetOverlap}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateOs({ allowWidgetOverlap: !state.os.allowWidgetOverlap })}
            />

            <SubLabel text="Notification badges" mutedClass={mutedText} />
            <ToggleRow
              label="Notification Listener access"
              checked={state.os.notificationListenerEnabled}
              accent={accentColor}
              headingClass={headingText}
              onToggle={handleRequestNotificationToggle}
            />
            <Segmented<BadgeStyleMode>
              value={state.os.badgeStyle}
              isDark={isDark}
              options={[
                { id: 'numeric', label: 'Counts' },
                { id: 'dot', label: 'Dots' },
                { id: 'tinted', label: 'Icon tint' },
              ]}
              onChange={(badgeStyle) => onUpdateOs({ badgeStyle })}
            />

            <SubLabel text="Left-screen feed" mutedClass={mutedText} />
            <Segmented<LeftScreenMode>
              value={state.os.leftScreenMode}
              isDark={isDark}
              options={[
                { id: 'off', label: 'Off' },
                { id: 'rss', label: 'RSS reader' },
                { id: 'suggestions', label: 'Glance board' },
              ]}
              onChange={(leftScreenMode) => onUpdateOs({ leftScreenMode })}
            />
          </section>
        )}

        {/* 5. GESTURES & SHORTCUTS */}
        {showSection('gestures') && (
          <section className={sectionCard}>
            <SectionHeader icon={Hand} title="Gestures & shortcuts" accent={accentColor} headingClass={headingText} />

            <SubLabel text="Screen gestures" mutedClass={mutedText} />
            <ToggleRow
              label="Double-tap to sleep (Accessibility)"
              checked={state.os.accessibilityLockEnabled}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() =>
                state.os.accessibilityLockEnabled
                  ? onUpdateOs({ accessibilityLockEnabled: false })
                  : onRequestAccessibilityEnable()
              }
            />
            <ToggleRow
              label="Swipe down for notifications / controls"
              checked={state.os.swipeDownNotifications}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() =>
                onUpdateOs({ swipeDownNotifications: !state.os.swipeDownNotifications })
              }
            />
            {state.os.swipeDownNotifications && (
              <div className="space-y-2 rounded-xl border border-zinc-500/20 p-2.5">
                <ToggleRow
                  label="Fallback to native system shade"
                  checked={state.os.fallbackToSystemShade}
                  accent={accentColor}
                  headingClass={headingText}
                  onToggle={() =>
                    onUpdateOs({ fallbackToSystemShade: !state.os.fallbackToSystemShade })
                  }
                />
                {!state.os.fallbackToSystemShade && (
                  <>
                    <div className="space-y-1">
                      <div className="flex items-center justify-between text-[10px]">
                        <span className={headingText}>Top swipe zone height</span>
                        <span className={`font-mono ${mutedText}`}>
                          y ≤ {state.os.topSwipeZonePercent}%
                        </span>
                      </div>
                      <Segmented<'15' | '25' | '35'>
                        value={String(state.os.topSwipeZonePercent) as '15' | '25' | '35'}
                        isDark={isDark}
                        options={[
                          { id: '15', label: 'Top Edge · 15%' },
                          { id: '25', label: 'Quarter · 25%' },
                          { id: '35', label: 'Third · 35%' },
                        ]}
                        onChange={(v) =>
                          onUpdateOs({ topSwipeZonePercent: Number(v) as 15 | 25 | 35 })
                        }
                      />
                    </div>
                    <MiniSlider
                      label="Left / right split zone"
                      value={state.os.splitPanelRatio}
                      min={25}
                      max={75}
                      unit="%"
                      accent={accentColor}
                      mutedClass={mutedText}
                      onChange={(splitPanelRatio) => onUpdateOs({ splitPanelRatio })}
                    />
                    <div className={`flex justify-between text-[9px] ${mutedText}`}>
                      <span>Left {state.os.splitPanelRatio}%: Notifications</span>
                      <span>Right {100 - state.os.splitPanelRatio}%: Control Panel</span>
                    </div>
                  </>
                )}
                <p className={`text-[9px] leading-snug ${mutedText}`}>
                  Triggers only from the top {state.os.topSwipeZonePercent}% of the screen. Touches below stay free for scrolling, dragging, and horizontal tabs.
                </p>
                <button
                  type="button"
                  onClick={onEditControlPanel}
                  className={`flex w-full items-center justify-between rounded-lg border px-2.5 py-2 text-[11px] font-medium transition-colors ${
                    isDark
                      ? 'border-zinc-700 text-zinc-100 hover:bg-zinc-800'
                      : 'border-zinc-300 text-zinc-800 hover:bg-zinc-100'
                  }`}
                >
                  <span className="inline-flex items-center gap-1.5">
                    <SlidersHorizontal className="h-3.5 w-3.5" style={{ color: accentColor }} aria-hidden="true" />
                    <span>Edit Control Panel</span>
                  </span>
                  <span className={`tabular-nums text-[10px] ${mutedText}`}>
                    Reorder / hide tiles
                  </span>
                </button>
              </div>
            )}
            <ToggleRow
              label="Swipe up opens drawer / search"
              checked={state.os.swipeUpDrawerEnabled}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateOs({ swipeUpDrawerEnabled: !state.os.swipeUpDrawerEnabled })}
            />
            <ToggleRow
              label="Pinch for overview"
              checked={state.os.pinchOverviewEnabled}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateOs({ pinchOverviewEnabled: !state.os.pinchOverviewEnabled })}
            />

            <SubLabel text="Icon swipe actions" mutedClass={mutedText} />
            <div className="grid grid-cols-2 gap-2">
              <label className="space-y-1">
                <span className={`text-[10px] ${mutedText}`}>Swipe up on icon</span>
                <select
                  value={state.os.iconSwipeUpAction}
                  onChange={(e) =>
                    onUpdateOs({ iconSwipeUpAction: e.target.value as IconSwipeAction })
                  }
                  className={`h-8 w-full rounded-lg border px-1.5 text-[10px] ${
                    isDark ? 'border-zinc-700 bg-zinc-950 text-zinc-100' : 'border-zinc-300 bg-zinc-50 text-zinc-900'
                  }`}
                >
                  <option value="none">None</option>
                  <option value="app-info">App info</option>
                  <option value="open-folder">Open folder</option>
                  <option value="quick-search">Quick search</option>
                </select>
              </label>
              <label className="space-y-1">
                <span className={`text-[10px] ${mutedText}`}>Swipe down on icon</span>
                <select
                  value={state.os.iconSwipeDownAction}
                  onChange={(e) =>
                    onUpdateOs({ iconSwipeDownAction: e.target.value as IconSwipeAction })
                  }
                  className={`h-8 w-full rounded-lg border px-1.5 text-[10px] ${
                    isDark ? 'border-zinc-700 bg-zinc-950 text-zinc-100' : 'border-zinc-300 bg-zinc-50 text-zinc-900'
                  }`}
                >
                  <option value="none">None</option>
                  <option value="app-info">App info</option>
                  <option value="open-folder">Open folder</option>
                  <option value="quick-search">Quick search</option>
                </select>
              </label>
            </div>

            <SubLabel text="Home button behavior" mutedClass={mutedText} />
            <Segmented<HomeButtonAction>
              value={state.os.homeButtonAction}
              isDark={isDark}
              options={[
                { id: 'search', label: 'Search' },
                { id: 'drawer', label: 'Drawer' },
                { id: 'nothing', label: 'Nothing' },
              ]}
              onChange={(homeButtonAction) => onUpdateOs({ homeButtonAction })}
            />
          </section>
        )}

        {/* 6. PRIVACY, BACKUP & ADVANCED */}
        {showSection('privacy') && (
          <section className={sectionCard}>
            <SectionHeader icon={Shield} title="Privacy, backup & advanced" accent={accentColor} headingClass={headingText} />

            <SubLabel text="App lock & safe lock screen" mutedClass={mutedText} />
            <button
              type="button"
              onClick={onOpenHiddenDrawer}
              className={`flex w-full items-center justify-between rounded-lg border px-2.5 py-2 ${
                isDark ? 'border-zinc-800 hover:bg-zinc-800/60' : 'border-zinc-200 hover:bg-zinc-50'
              }`}
            >
              <span>Hidden drawer & Keystore lock</span>
              <span className="font-medium" style={{ color: accentColor }}>
                {state.pinLock.enabled ? 'PIN active' : 'Configure'}
              </span>
            </button>
            <button
              type="button"
              onClick={onOpenWallpaperPicker}
              className={`flex w-full items-center justify-between rounded-lg border px-2.5 py-2 ${
                isDark ? 'border-zinc-800 hover:bg-zinc-800/60' : 'border-zinc-200 hover:bg-zinc-50'
              }`}
            >
              <span>Set Home / Lock screen wallpaper</span>
              <span className={`font-mono text-[9px] ${mutedText}`}>FLAG_LOCK</span>
            </button>
            <button
              type="button"
              onClick={onOpenSystemLockSettings}
              className={`flex w-full items-center justify-between rounded-lg border px-2.5 py-2 ${
                isDark ? 'border-zinc-800 hover:bg-zinc-800/60' : 'border-zinc-200 hover:bg-zinc-50'
              }`}
            >
              <span className="text-left">
                <span className="block">System Lock Screen settings</span>
                <span className={`block font-mono text-[9px] ${mutedText}`}>
                  ACTION_SECURITY_SETTINGS · native Keyguard
                </span>
              </span>
              <span className="text-[10px] font-medium" style={{ color: accentColor }}>
                Open
              </span>
            </button>

            <div className="space-y-2 rounded-xl border border-zinc-500/20 p-2.5">
              <div className={`text-[10px] font-semibold uppercase tracking-wider ${mutedText}`}>
                Internal PIN / vault page style
              </div>
              <div className="grid grid-cols-2 gap-2 text-[10px]">
                <label className="space-y-1">
                  <span className={mutedText}>Background</span>
                  <select
                    value={state.os.lockScreenStyle.bgStyle}
                    onChange={(e) =>
                      onUpdateOs({
                        lockScreenStyle: {
                          ...state.os.lockScreenStyle,
                          bgStyle: e.target.value as LockBgStyle,
                        },
                      })
                    }
                    className={`h-7 w-full rounded-lg border px-1.5 ${
                      isDark ? 'border-zinc-700 bg-zinc-950 text-zinc-100' : 'border-zinc-300 bg-zinc-50 text-zinc-900'
                    }`}
                  >
                    <option value="scrim">Solid scrim (default)</option>
                    <option value="wallpaper">Lock wallpaper</option>
                    <option value="amoled">True AMOLED</option>
                    <option value="blur">Blurred wallpaper</option>
                  </select>
                </label>
                <label className="space-y-1">
                  <span className={mutedText}>Keypad</span>
                  <select
                    value={state.os.lockScreenStyle.keypadStyle}
                    onChange={(e) =>
                      onUpdateOs({
                        lockScreenStyle: {
                          ...state.os.lockScreenStyle,
                          keypadStyle: e.target.value as LockKeypadStyle,
                        },
                      })
                    }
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
                    value={state.os.lockScreenStyle.accentPreset}
                    onChange={(e) =>
                      onUpdateOs({
                        lockScreenStyle: {
                          ...state.os.lockScreenStyle,
                          accentPreset: e.target.value as LockAccentPreset,
                        },
                      })
                    }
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
                  <span className={mutedText}>Biometric layout</span>
                  <select
                    value={state.os.lockScreenStyle.biometricLayout}
                    onChange={(e) =>
                      onUpdateOs({
                        lockScreenStyle: {
                          ...state.os.lockScreenStyle,
                          biometricLayout: e.target.value as LockBiometricLayout,
                        },
                      })
                    }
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
              <ToggleRow
                label="Show clock & date header"
                checked={state.os.lockScreenStyle.showClock}
                accent={accentColor}
                headingClass={headingText}
                onToggle={() =>
                  onUpdateOs({
                    lockScreenStyle: {
                      ...state.os.lockScreenStyle,
                      showClock: !state.os.lockScreenStyle.showClock,
                    },
                  })
                }
              />
              <input
                type="text"
                maxLength={32}
                value={state.os.lockScreenStyle.greetingText}
                onChange={(e) =>
                  onUpdateOs({
                    lockScreenStyle: {
                      ...state.os.lockScreenStyle,
                      greetingText: e.target.value,
                    },
                  })
                }
                placeholder="Custom vault greeting"
                className={`h-7 w-full rounded-lg border px-2 text-[11px] ${
                  isDark ? 'border-zinc-700 bg-zinc-950 text-zinc-100' : 'border-zinc-300 bg-zinc-50 text-zinc-900'
                }`}
              />
              <p className={`text-[9px] leading-snug ${mutedText}`}>
                Zero SYSTEM_ALERT_WINDOW overlays. Real Android Keyguard clock &amp; notifications stay untouched.
              </p>
            </div>

            <SubLabel text="Backup & restore" mutedClass={mutedText} />
            <div className="flex gap-2">
              <button
                type="button"
                onClick={onExportJson}
                className="flex h-8 flex-1 items-center justify-center gap-1.5 rounded-lg text-[11px] font-medium"
                style={{ backgroundColor: accentColor, color: onAccent }}
              >
                <Download className="h-3.5 w-3.5" aria-hidden="true" />
                <span>Export JSON</span>
              </button>
              <button
                type="button"
                onClick={() => fileRef.current?.click()}
                className={`flex h-8 flex-1 items-center justify-center gap-1.5 rounded-lg border text-[11px] font-medium ${
                  isDark ? 'border-zinc-700 text-zinc-200' : 'border-zinc-300 text-zinc-800'
                }`}
              >
                <Upload className="h-3.5 w-3.5" aria-hidden="true" />
                <span>Import</span>
              </button>
              <input ref={fileRef} type="file" accept="application/json,.json" onChange={handleFilePick} className="hidden" />
            </div>
            <ToggleRow
              label="Optional SAF / cloud backup folder"
              checked={state.os.cloudSafBackupEnabled}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() => onUpdateOs({ cloudSafBackupEnabled: !state.os.cloudSafBackupEnabled })}
            />

            <SubLabel text="Performance & low-RAM tuning" mutedClass={mutedText} />
            <ToggleRow
              label="Low-End / Performance Mode (3 GB RAM)"
              checked={state.os.lowEndPerformanceMode}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() =>
                onUpdateOs({
                  lowEndPerformanceMode: !state.os.lowEndPerformanceMode,
                  ...( !state.os.lowEndPerformanceMode ? { useRealtimeBlur: false } : {}),
                })
              }
            />
            <p className={`text-[10px] leading-snug ${mutedText}`}>
              Disables shadows, parallax, and heavy transitions for 720×1600 HD+ / Helio P22 devices.
            </p>
            <ToggleRow
              label="Real-time GPU blur (RenderEffect)"
              checked={state.os.useRealtimeBlur && !state.os.lowEndPerformanceMode}
              accent={accentColor}
              headingClass={headingText}
              onToggle={() =>
                onUpdateOs({
                  useRealtimeBlur: !state.os.useRealtimeBlur,
                  ...( !state.os.useRealtimeBlur ? { lowEndPerformanceMode: false } : {}),
                })
              }
            />
            <p className={`text-[10px] leading-snug ${mutedText}`}>
              Off by default — uses lightweight translucent solid-color scrims to stay well under 80 MB PSS.
            </p>
            <div className="space-y-1">
              <div className="flex items-center justify-between text-[10px]">
                <span className={headingText}>Android API compatibility preview</span>
                <span className={`font-mono ${mutedText}`}>minSdk 29</span>
              </div>
              <Segmented<'29' | '30' | '31' | '35'>
                value={String(state.os.simulatedApiLevel) as '29' | '30' | '31' | '35'}
                isDark={isDark}
                options={[
                  { id: '29', label: 'A10' },
                  { id: '30', label: 'A11' },
                  { id: '31', label: 'A12' },
                  { id: '35', label: 'A15' },
                ]}
                onChange={(v) => onUpdateOs({ simulatedApiLevel: Number(v) as 29 | 30 | 31 | 35 })}
              />
              <p className={`text-[10px] leading-snug ${mutedText}`}>
                {state.os.simulatedApiLevel >= 31
                  ? 'API 31+: Dynamic Material You wallpaper colors active.'
                  : 'API 29–30 (Android 10/11): Safe static fallback palette active.'}
              </p>
            </div>
            <div className="flex items-center justify-between gap-2">
              <span className={headingText}>Animation speed</span>
              <Segmented<AnimationSpeedMode>
                value={state.os.animationSpeed}
                isDark={isDark}
                options={[
                  { id: 'normal', label: 'Normal' },
                  { id: 'fast', label: 'Fast' },
                  { id: 'off', label: 'Off' },
                ]}
                onChange={(animationSpeed) => onUpdateOs({ animationSpeed })}
              />
            </div>
            <div className="grid grid-cols-2 gap-2">
              <button
                type="button"
                onClick={onClearIconCache}
                className={`flex h-8 items-center justify-center gap-1.5 rounded-lg border text-[10px] font-medium ${
                  isDark ? 'border-zinc-700 text-zinc-200 hover:bg-zinc-800' : 'border-zinc-300 text-zinc-800 hover:bg-zinc-100'
                }`}
              >
                <Trash2 className="h-3 w-3" aria-hidden="true" />
                <span>Clear icon cache</span>
              </button>
              <button
                type="button"
                onClick={onRestartLauncher}
                className={`flex h-8 items-center justify-center gap-1.5 rounded-lg border text-[10px] font-medium ${
                  isDark ? 'border-zinc-700 text-zinc-200 hover:bg-zinc-800' : 'border-zinc-300 text-zinc-800 hover:bg-zinc-100'
                }`}
              >
                <RefreshCw className="h-3 w-3" aria-hidden="true" />
                <span>Restart launcher</span>
              </button>
            </div>

            <SubLabel text="Live permission inspector" mutedClass={mutedText} />
            <div className="space-y-2 text-[11px]">
              <PermRow
                title="Default home role"
                detail="ACTION_HOME_SETTINGS"
                status={state.isDefaultLauncher ? 'Default' : 'Set'}
                onClick={onOpenDefaultChooser}
                accent={accentColor}
              />
              <PermRow
                title="Accessibility lock"
                detail="Double-tap sleep only (no DeviceAdmin)"
                status={state.os.accessibilityLockEnabled ? 'On' : 'Off'}
                onClick={() =>
                  state.os.accessibilityLockEnabled
                    ? onUpdateOs({ accessibilityLockEnabled: false })
                    : onRequestAccessibilityEnable()
                }
                accent={accentColor}
              />
              <PermRow
                title="Notification access"
                detail="Unread badges · OTP safe"
                status={state.os.notificationListenerEnabled ? 'On' : 'Off'}
                onClick={handleRequestNotificationToggle}
                accent={accentColor}
              />
              <PermRow
                title="Usage access"
                detail="PACKAGE_USAGE_STATS"
                status={state.os.usageAccessGranted ? 'On' : 'Off'}
                onClick={() => onUpdateOs({ usageAccessGranted: !state.os.usageAccessGranted })}
                accent={accentColor}
              />
              <PermRow
                title="Contacts search"
                detail="READ_CONTACTS (opt-in)"
                status={state.contactsPermissionGranted ? 'On' : 'Off'}
                onClick={onToggleContactsPermission}
                accent={accentColor}
              />
            </div>

            {state.uninstalledAppIds.length > 0 && (
              <button
                type="button"
                onClick={onRestoreUninstalled}
                className="flex w-full items-center justify-center gap-1.5 rounded-lg border border-dashed border-zinc-500/50 py-1.5 text-[10px] font-medium"
              >
                <RotateCcw className="h-3 w-3" aria-hidden="true" />
                <span>Restore {state.uninstalledAppIds.length} uninstalled sample app(s)</span>
              </button>
            )}

            <div className="border-t border-zinc-500/20 pt-2.5">
              <div className="flex items-center gap-1.5 text-[11px] font-medium">
                <Info className="h-3.5 w-3.5" style={{ color: accentColor }} aria-hidden="true" />
                <span>Teelee Interactives · GridLaunch</span>
              </div>
              <p className={`mt-1 text-[10px] leading-relaxed ${mutedText}`}>
                Zero login, offline-first, no ads or trackers ({APP_CATALOG.length - state.uninstalledAppIds.length} apps indexed locally).
              </p>
            </div>
          </section>
        )}
      </div>

      {/* Explicit Notification Listener In-App Disclosure */}
      {notifDisclosureOpen && (
        <div className="absolute inset-0 z-50 flex items-center justify-center bg-black/70 p-4 backdrop-blur-sm">
          <div
            className={`animate-modal-in w-full max-w-[300px] rounded-3xl border p-5 shadow-2xl ${
              isDark ? 'border-zinc-800 bg-zinc-900 text-zinc-100' : 'border-zinc-200 bg-white text-zinc-900'
            }`}
          >
            <div className="flex items-start gap-2.5">
              <Bell className="mt-0.5 h-5 w-5 shrink-0" style={{ color: accentColor }} aria-hidden="true" />
              <div>
                <h4 className="text-sm font-semibold">Notification access notice</h4>
                <p className="mt-1.5 text-xs leading-relaxed opacity-85">
                  GridLaunch reads active notification counts only to show app badges locally on this device. Android 15+ sensitive OTP codes are redacted and nothing leaves your phone.
                </p>
              </div>
            </div>
            <div className="mt-4 flex gap-2">
              <button
                type="button"
                onClick={() => setNotifDisclosureOpen(false)}
                className={`h-9 flex-1 rounded-xl border text-xs font-medium ${
                  isDark ? 'border-zinc-700' : 'border-zinc-300'
                }`}
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  onUpdateOs({ notificationListenerEnabled: true });
                  setNotifDisclosureOpen(false);
                }}
                className="h-9 flex-1 rounded-xl text-xs font-medium"
                style={{ backgroundColor: accentColor, color: onAccent }}
              >
                Enable badges
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

function SectionHeader({
  icon: Icon,
  title,
  accent,
  headingClass,
}: {
  icon: typeof Sparkles;
  title: string;
  accent: string;
  headingClass: string;
}) {
  return (
    <div className="flex items-center gap-2 font-semibold">
      <Icon className="h-3.5 w-3.5 shrink-0" style={{ color: accent }} aria-hidden="true" />
      <span className={headingClass}>{title}</span>
    </div>
  );
}

function SubLabel({ text, mutedClass }: { text: string; mutedClass: string }) {
  return (
    <div className={`border-t border-zinc-500/15 pt-2 text-[10px] font-semibold uppercase tracking-wider ${mutedClass}`}>
      {text}
    </div>
  );
}

function ToggleRow({
  label,
  checked,
  accent,
  headingClass,
  onToggle,
}: {
  label: string;
  checked: boolean;
  accent: string;
  headingClass: string;
  onToggle: () => void;
}) {
  return (
    <button
      type="button"
      onClick={onToggle}
      className="flex w-full items-center justify-between gap-2 py-0.5 text-left"
    >
      <span className={`text-[11px] ${headingClass}`}>{label}</span>
      <span
        className="shrink-0 text-[10px] font-semibold"
        style={{ color: checked ? accent : undefined }}
      >
        {checked ? 'On' : 'Off'}
      </span>
    </button>
  );
}

function Segmented<T extends string>({
  value,
  options,
  isDark,
  onChange,
}: {
  value: T;
  options: { id: T; label: string }[];
  isDark: boolean;
  onChange: (next: T) => void;
}) {
  return (
    <div className={`inline-flex w-full rounded-lg p-0.5 ${isDark ? 'bg-zinc-950' : 'bg-zinc-100'}`}>
      {options.map((opt) => (
        <button
          key={opt.id}
          type="button"
          onClick={() => onChange(opt.id)}
          className={`flex-1 whitespace-nowrap rounded-md px-2 py-1 text-[10px] font-medium transition-colors ${
            value === opt.id
              ? isDark
                ? 'bg-zinc-800 text-zinc-100'
                : 'bg-white text-zinc-900 shadow-xs'
              : 'opacity-60 hover:opacity-90'
          }`}
        >
          {opt.label}
        </button>
      ))}
    </div>
  );
}

function MiniSlider({
  label,
  value,
  min,
  max,
  unit,
  accent,
  mutedClass,
  onChange,
}: {
  label: string;
  value: number;
  min: number;
  max: number;
  unit: string;
  accent: string;
  mutedClass: string;
  onChange: (v: number) => void;
}) {
  return (
    <div className="space-y-1">
      <div className="flex items-center justify-between text-[10px]">
        <span className={mutedClass}>{label}</span>
        <span className="font-mono font-medium tabular-nums">
          {value}
          {unit}
        </span>
      </div>
      <input
        type="range"
        min={min}
        max={max}
        value={value}
        onChange={(e) => onChange(Number(e.target.value))}
        className="h-1.5 w-full cursor-pointer appearance-none rounded-lg bg-zinc-500/25"
        style={{ accentColor: accent }}
      />
    </div>
  );
}

function MiniStepper({
  label,
  value,
  min,
  max,
  isDark,
  onChange,
}: {
  label: string;
  value: number;
  min: number;
  max: number;
  isDark: boolean;
  onChange: (n: number) => void;
}) {
  return (
    <div
      className={`flex items-center justify-between rounded-lg border px-2 py-1 ${
        isDark ? 'border-zinc-800 bg-zinc-950/60' : 'border-zinc-200 bg-zinc-50'
      }`}
    >
      <span className="text-[10px] opacity-75">{label}</span>
      <div className="flex items-center gap-1">
        <button
          type="button"
          onClick={() => onChange(Math.max(min, value - 1))}
          disabled={value <= min}
          className="h-5 w-5 rounded text-xs disabled:opacity-30"
        >
          −
        </button>
        <span className="w-3 text-center text-[11px] font-semibold tabular-nums">{value}</span>
        <button
          type="button"
          onClick={() => onChange(Math.min(max, value + 1))}
          disabled={value >= max}
          className="h-5 w-5 rounded text-xs disabled:opacity-30"
        >
          +
        </button>
      </div>
    </div>
  );
}

function PermRow({
  title,
  detail,
  status,
  onClick,
  accent,
}: {
  title: string;
  detail: string;
  status: string;
  onClick?: () => void;
  accent?: string;
}) {
  return (
    <div className="flex items-center justify-between gap-2">
      <div className="min-w-0">
        <div className="truncate font-medium">{title}</div>
        <div className="truncate font-mono text-[9px] opacity-60">{detail}</div>
      </div>
      {onClick ? (
        <button
          type="button"
          onClick={onClick}
          className="shrink-0 rounded-md border border-zinc-400/40 px-2 py-0.5 text-[10px] font-medium"
          style={{ color: status === 'On' || status === 'Default' ? accent : undefined }}
        >
          {status}
        </button>
      ) : (
        <span className="shrink-0 text-[10px] opacity-65">{status}</span>
      )}
    </div>
  );
}
