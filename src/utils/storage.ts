import type {
  BackupPayload,
  DrawerSortMode,
  IconPackId,
  IconShape,
  LauncherState,
  ThemeMode,
  WidgetInstance,
} from '../types/launcher';
import {
  APP_CATALOG,
  ICON_PACK_PRESETS,
  RELEASE_ASSET_PACKS,
  WALLPAPER_PRESETS,
  createInitialLauncherState,
} from '../data/catalog';
import { DEFAULT_CONTROL_TILE_ORDER } from '../data/controlTiles';

const STORAGE_KEY = 'gridlaunch.phase2.state.v2';
const LEGACY_STORAGE_KEY = 'gridlaunch.phase1.state.v1';

const VALID_THEMES: ThemeMode[] = ['dark', 'light', 'amoled'];
const VALID_SORTS: DrawerSortMode[] = ['alpha', 'recent', 'usage'];
const VALID_SHAPES: IconShape[] = ['squircle', 'rounded', 'circle', 'teardrop', 'hexagon'];
const KNOWN_APP_IDS = new Set(APP_CATALOG.map((a) => a.id));
const KNOWN_WALLPAPERS = new Set(WALLPAPER_PRESETS.map((w) => w.id));
const KNOWN_PACKS = new Set<IconPackId>(ICON_PACK_PRESETS.map((p) => p.id));
const KNOWN_ASSETS = new Set(RELEASE_ASSET_PACKS.map((p) => p.id));

function sanitizeWidgets(raw: unknown, fallback: WidgetInstance[]): WidgetInstance[] {
  if (!Array.isArray(raw)) return fallback;
  return raw
    .filter((w): w is WidgetInstance => Boolean(w && typeof w === 'object' && typeof w.id === 'string' && typeof w.title === 'string'))
    .slice(0, 8)
    .map((w, idx) => ({
      id: w.id,
      title: w.title.slice(0, 32),
      subtitle: typeof w.subtitle === 'string' ? w.subtitle.slice(0, 48) : '',
      providerComponent: typeof w.providerComponent === 'string' ? w.providerComponent : 'com.teelee.gridlaunch/.widget.Custom',
      kind:
        w.kind === 'glance-clock' ||
        w.kind === 'glance-calendar' ||
        w.kind === 'glance-media' ||
        w.kind === 'third-party'
          ? w.kind
          : 'third-party',
      colSpan: clampInt(w.colSpan, 1, 4, 2),
      rowSpan: clampInt(w.rowSpan, 1, 3, 1),
      zIndex: typeof w.zIndex === 'number' && Number.isFinite(w.zIndex) ? Math.round(w.zIndex) : idx + 1,
      stackGroupId: typeof w.stackGroupId === 'string' && w.stackGroupId.trim() ? w.stackGroupId : undefined,
      isThirdParty: Boolean(w.isThirdParty),
      weatherLocation: typeof w.weatherLocation === 'string' ? w.weatherLocation : undefined,
    }));
}

export function loadLauncherState(): LauncherState {
  const fallback = createInitialLauncherState();
  try {
    const raw = localStorage.getItem(STORAGE_KEY) ?? localStorage.getItem(LEGACY_STORAGE_KEY);
    if (!raw) return fallback;
    const parsed = JSON.parse(raw) as Partial<LauncherState>;
    if (!parsed || typeof parsed !== 'object') return fallback;

    return {
      ...fallback,
      ...parsed,
      schemaVersion: 2,
      theme: VALID_THEMES.includes(parsed.theme as ThemeMode) ? (parsed.theme as ThemeMode) : fallback.theme,
      wallpaperId: KNOWN_WALLPAPERS.has(parsed.wallpaperId ?? '') ? parsed.wallpaperId! : fallback.wallpaperId,
      drawerSort: VALID_SORTS.includes(parsed.drawerSort as DrawerSortMode)
        ? (parsed.drawerSort as DrawerSortMode)
        : fallback.drawerSort,
      grid: {
        columns: clampInt(parsed.grid?.columns, 4, 6, fallback.grid.columns),
        rows: clampInt(parsed.grid?.rows, 4, 7, fallback.grid.rows),
        dockSize: clampInt(parsed.grid?.dockSize, 3, 6, fallback.grid.dockSize),
        showLabels: typeof parsed.grid?.showLabels === 'boolean' ? parsed.grid.showLabels : fallback.grid.showLabels,
        showDockLabels:
          typeof parsed.grid?.showDockLabels === 'boolean'
            ? parsed.grid.showDockLabels
            : fallback.grid.showDockLabels,
        iconShape: VALID_SHAPES.includes(parsed.grid?.iconShape as IconShape)
          ? parsed.grid!.iconShape
          : fallback.grid.iconShape,
        iconSize:
          parsed.grid?.iconSize === 'sm' ||
          parsed.grid?.iconSize === 'md' ||
          parsed.grid?.iconSize === 'lg'
            ? parsed.grid.iconSize
            : fallback.grid.iconSize,
        iconPadding: clampInt(parsed.grid?.iconPadding, 4, 16, fallback.grid.iconPadding),
        subgridEnabled:
          typeof parsed.grid?.subgridEnabled === 'boolean'
            ? parsed.grid.subgridEnabled
            : fallback.grid.subgridEnabled,
        iconNormalization:
          typeof parsed.grid?.iconNormalization === 'boolean'
            ? parsed.grid.iconNormalization
            : fallback.grid.iconNormalization,
        labelSize:
          parsed.grid?.labelSize === 'sm' ||
          parsed.grid?.labelSize === 'md' ||
          parsed.grid?.labelSize === 'lg'
            ? parsed.grid.labelSize
            : fallback.grid.labelSize,
        labelColorMode:
          parsed.grid?.labelColorMode === 'auto' ||
          parsed.grid?.labelColorMode === 'white' ||
          parsed.grid?.labelColorMode === 'dark' ||
          parsed.grid?.labelColorMode === 'accent'
            ? parsed.grid.labelColorMode
            : fallback.grid.labelColorMode,
        labelShadow:
          typeof parsed.grid?.labelShadow === 'boolean'
            ? parsed.grid.labelShadow
            : fallback.grid.labelShadow,
        labelSingleLine:
          typeof parsed.grid?.labelSingleLine === 'boolean'
            ? parsed.grid.labelSingleLine
            : fallback.grid.labelSingleLine,
        fontFamily:
          parsed.grid?.fontFamily === 'dm-sans' ||
          parsed.grid?.fontFamily === 'plus-jakarta' ||
          parsed.grid?.fontFamily === 'system' ||
          parsed.grid?.fontFamily === 'jetbrains-mono'
            ? parsed.grid.fontFamily
            : fallback.grid.fontFamily,
        fontScale:
          parsed.grid?.fontScale === 'compact' ||
          parsed.grid?.fontScale === 'default' ||
          parsed.grid?.fontScale === 'large'
            ? parsed.grid.fontScale
            : fallback.grid.fontScale,
      },
      homeAppIds: Array.isArray(parsed.homeAppIds)
        ? parsed.homeAppIds.filter((id) => typeof id === 'string' && KNOWN_APP_IDS.has(id))
        : fallback.homeAppIds,
      homePageCount: clampInt(parsed.homePageCount, 1, 8, fallback.homePageCount),
      homeItemPositions:
        parsed.homeItemPositions && typeof parsed.homeItemPositions === 'object'
          ? Object.fromEntries(
              Object.entries(parsed.homeItemPositions)
                .filter(([k, v]) => KNOWN_APP_IDS.has(k) && v && typeof v === 'object')
                .map(([k, v]) => {
                  const pos = v as { pageIndex?: unknown; row?: unknown; col?: unknown };
                  return [
                    k,
                    {
                      pageIndex: clampInt(pos.pageIndex, 0, 7, 0),
                      row: clampInt(pos.row, 0, 6, 0),
                      col: clampInt(pos.col, 0, 5, 0),
                    },
                  ];
                })
            )
          : fallback.homeItemPositions,
      dockAppIds: Array.isArray(parsed.dockAppIds)
        ? parsed.dockAppIds.filter((id) => typeof id === 'string' && KNOWN_APP_IDS.has(id))
        : fallback.dockAppIds,
      hiddenAppIds: Array.isArray(parsed.hiddenAppIds)
        ? parsed.hiddenAppIds.filter((id) => typeof id === 'string' && KNOWN_APP_IDS.has(id))
        : fallback.hiddenAppIds,
      uninstalledAppIds: Array.isArray(parsed.uninstalledAppIds)
        ? parsed.uninstalledAppIds.filter((id) => typeof id === 'string' && KNOWN_APP_IDS.has(id))
        : fallback.uninstalledAppIds,
      bloatwareAppIds: Array.isArray(parsed.bloatwareAppIds)
        ? parsed.bloatwareAppIds.filter((id) => typeof id === 'string' && KNOWN_APP_IDS.has(id))
        : fallback.bloatwareAppIds,
      lockedAppIds: Array.isArray(parsed.lockedAppIds)
        ? parsed.lockedAppIds.filter((id) => typeof id === 'string' && KNOWN_APP_IDS.has(id))
        : fallback.lockedAppIds,
      widgets: sanitizeWidgets(parsed.widgets, fallback.widgets),
      folders: Array.isArray(parsed.folders)
        ? parsed.folders
            .filter(
              (f) =>
                f &&
                typeof f.id === 'string' &&
                typeof f.name === 'string' &&
                f.name.trim().length > 0 &&
                Array.isArray(f.appIds)
            )
            .map((f) => ({
              id: f.id,
              name: f.name.trim().slice(0, 28),
              appIds: f.appIds.filter((id) => typeof id === 'string' && KNOWN_APP_IDS.has(id)),
            }))
        : fallback.folders,
      labelOverrides:
        parsed.labelOverrides && typeof parsed.labelOverrides === 'object'
          ? Object.fromEntries(
              Object.entries(parsed.labelOverrides).filter(
                ([k, v]) => KNOWN_APP_IDS.has(k) && typeof v === 'string' && v.trim().length > 0
              )
            )
          : fallback.labelOverrides,
      pinLock: {
        enabled: Boolean(parsed.pinLock?.enabled && parsed.pinLock?.saltHex && parsed.pinLock?.hashHex),
        saltHex: typeof parsed.pinLock?.saltHex === 'string' ? parsed.pinLock.saltHex : '',
        hashHex: typeof parsed.pinLock?.hashHex === 'string' ? parsed.pinLock.hashHex : '',
        biometricEnabled:
          typeof parsed.pinLock?.biometricEnabled === 'boolean'
            ? parsed.pinLock.biometricEnabled
            : fallback.pinLock.biometricEnabled,
        lockHiddenDrawer:
          typeof parsed.pinLock?.lockHiddenDrawer === 'boolean'
            ? parsed.pinLock.lockHiddenDrawer
            : fallback.pinLock.lockHiddenDrawer,
      },
      os: {
        ...fallback.os,
        ...(parsed.os && typeof parsed.os === 'object' ? parsed.os : {}),
        iconPackId:
          parsed.os?.iconPackId && KNOWN_PACKS.has(parsed.os.iconPackId)
            ? parsed.os.iconPackId
            : fallback.os.iconPackId,
        enabledAssetPackIds: Array.isArray(parsed.os?.enabledAssetPackIds)
          ? parsed.os.enabledAssetPackIds.filter((id) => KNOWN_ASSETS.has(id))
          : fallback.os.enabledAssetPackIds,
        lowEndPerformanceMode:
          typeof parsed.os?.lowEndPerformanceMode === 'boolean'
            ? parsed.os.lowEndPerformanceMode
            : fallback.os.lowEndPerformanceMode,
        useRealtimeBlur:
          typeof parsed.os?.useRealtimeBlur === 'boolean'
            ? parsed.os.useRealtimeBlur
            : fallback.os.useRealtimeBlur,
        simulatedApiLevel:
          parsed.os?.simulatedApiLevel === 29 ||
          parsed.os?.simulatedApiLevel === 30 ||
          parsed.os?.simulatedApiLevel === 31 ||
          parsed.os?.simulatedApiLevel === 35
            ? parsed.os.simulatedApiLevel
            : fallback.os.simulatedApiLevel,
        lockWallpaperId: KNOWN_WALLPAPERS.has(parsed.os?.lockWallpaperId ?? '')
          ? parsed.os!.lockWallpaperId
          : fallback.os.lockWallpaperId,
        customLockWallpaperSrc:
          typeof parsed.os?.customLockWallpaperSrc === 'string'
            ? parsed.os.customLockWallpaperSrc
            : null,
        lockScreenStyle: {
          bgStyle:
            parsed.os?.lockScreenStyle?.bgStyle === 'scrim' ||
            parsed.os?.lockScreenStyle?.bgStyle === 'wallpaper' ||
            parsed.os?.lockScreenStyle?.bgStyle === 'amoled' ||
            parsed.os?.lockScreenStyle?.bgStyle === 'blur'
              ? parsed.os.lockScreenStyle.bgStyle
              : fallback.os.lockScreenStyle.bgStyle,
          accentPreset:
            parsed.os?.lockScreenStyle?.accentPreset === 'auto' ||
            parsed.os?.lockScreenStyle?.accentPreset === 'emerald' ||
            parsed.os?.lockScreenStyle?.accentPreset === 'amber' ||
            parsed.os?.lockScreenStyle?.accentPreset === 'slate' ||
            parsed.os?.lockScreenStyle?.accentPreset === 'rose'
              ? parsed.os.lockScreenStyle.accentPreset
              : fallback.os.lockScreenStyle.accentPreset,
          keypadStyle:
            parsed.os?.lockScreenStyle?.keypadStyle === 'circle' ||
            parsed.os?.lockScreenStyle?.keypadStyle === 'grid' ||
            parsed.os?.lockScreenStyle?.keypadStyle === 'minimal'
              ? parsed.os.lockScreenStyle.keypadStyle
              : fallback.os.lockScreenStyle.keypadStyle,
          showClock:
            typeof parsed.os?.lockScreenStyle?.showClock === 'boolean'
              ? parsed.os.lockScreenStyle.showClock
              : fallback.os.lockScreenStyle.showClock,
          greetingText:
            typeof parsed.os?.lockScreenStyle?.greetingText === 'string'
              ? parsed.os.lockScreenStyle.greetingText.slice(0, 32)
              : fallback.os.lockScreenStyle.greetingText,
          biometricLayout:
            parsed.os?.lockScreenStyle?.biometricLayout === 'inline' ||
            parsed.os?.lockScreenStyle?.biometricLayout === 'pill' ||
            parsed.os?.lockScreenStyle?.biometricLayout === 'hidden'
              ? parsed.os.lockScreenStyle.biometricLayout
              : fallback.os.lockScreenStyle.biometricLayout,
        },
        splitPanelRatio: clampInt(parsed.os?.splitPanelRatio, 25, 75, fallback.os.splitPanelRatio),
        topSwipeZonePercent:
          parsed.os?.topSwipeZonePercent === 15 ||
          parsed.os?.topSwipeZonePercent === 25 ||
          parsed.os?.topSwipeZonePercent === 35
            ? parsed.os.topSwipeZonePercent
            : fallback.os.topSwipeZonePercent,
        fallbackToSystemShade:
          typeof parsed.os?.fallbackToSystemShade === 'boolean'
            ? parsed.os.fallbackToSystemShade
            : fallback.os.fallbackToSystemShade,
        writeSettingsGranted:
          typeof parsed.os?.writeSettingsGranted === 'boolean'
            ? parsed.os.writeSettingsGranted
            : fallback.os.writeSettingsGranted,
        notificationPolicyGranted:
          typeof parsed.os?.notificationPolicyGranted === 'boolean'
            ? parsed.os.notificationPolicyGranted
            : fallback.os.notificationPolicyGranted,
        controlPanelTileOrder: (() => {
          const validSet = new Set<string>(DEFAULT_CONTROL_TILE_ORDER);
          const raw = Array.isArray(parsed.os?.controlPanelTileOrder)
            ? parsed.os!.controlPanelTileOrder.filter((id): id is string => typeof id === 'string' && validSet.has(id))
            : [];
          const unique = Array.from(new Set(raw));
          for (const id of DEFAULT_CONTROL_TILE_ORDER) {
            if (!unique.includes(id)) unique.push(id);
          }
          return unique;
        })(),
        controlPanelHiddenTileIds: Array.isArray(parsed.os?.controlPanelHiddenTileIds)
          ? Array.from(
              new Set(
                parsed.os!.controlPanelHiddenTileIds.filter(
                  (id): id is string => typeof id === 'string' && DEFAULT_CONTROL_TILE_ORDER.includes(id as never)
                )
              )
            )
          : fallback.os.controlPanelHiddenTileIds,
      },
      checks: {
        ...fallback.checks,
        ...(parsed.checks && typeof parsed.checks === 'object' ? parsed.checks : {}),
      },
    };
  } catch {
    return fallback;
  }
}

export function saveLauncherState(state: LauncherState): void {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
  } catch {
    // Ignore storage quota errors gracefully
  }
}

export function buildBackupPayload(state: LauncherState): BackupPayload {
  const { accessibilityDisclosureAccepted: _omitted, ...osPortable } = state.os;
  void _omitted;
  return {
    app: 'GridLaunch',
    vendor: 'Teelee Interactives',
    schemaVersion: 2,
    exportedAt: new Date().toISOString(),
    widgetRebindNote:
      'Third-party AppWidgetHost bindings store provider component names and dimensions only; on a new device you may need to re-bind third-party widgets via Android widget picker.',
    config: {
      theme: state.theme,
      wallpaperId: state.wallpaperId,
      materialYouEnabled: state.materialYouEnabled,
      grid: { ...state.grid },
      drawerSort: state.drawerSort,
      groupByCategory: state.groupByCategory,
      hideBloatware: state.hideBloatware,
      homeAppIds: [...state.homeAppIds],
      dockAppIds: [...state.dockAppIds],
      folders: state.folders.map((f) => ({ ...f, appIds: [...f.appIds] })),
      widgets: state.widgets.map((w) => ({ ...w })),
      hiddenAppIds: [...state.hiddenAppIds],
      bloatwareAppIds: [...state.bloatwareAppIds],
      lockedAppIds: [...state.lockedAppIds],
      labelOverrides: { ...state.labelOverrides },
      os: {
        ...osPortable,
        focusAllowedAppIds: [...osPortable.focusAllowedAppIds],
        appTimersMinutes: { ...osPortable.appTimersMinutes },
        appMinutesUsedToday: { ...osPortable.appMinutesUsedToday },
        perAppIconOverrides: { ...osPortable.perAppIconOverrides },
        enabledAssetPackIds: [...osPortable.enabledAssetPackIds],
      },
    },
  };
}

export function validateAndApplyBackup(
  rawJson: string,
  currentState: LauncherState
): { ok: true; nextState: LauncherState; summary: string } | { ok: false; error: string } {
  let parsed: Partial<BackupPayload>;
  try {
    parsed = JSON.parse(rawJson) as Partial<BackupPayload>;
  } catch {
    return { ok: false, error: 'Invalid JSON syntax. Check commas, quotes, and braces.' };
  }

  if (!parsed || typeof parsed !== 'object') {
    return { ok: false, error: 'Backup file must be a JSON object.' };
  }
  if (parsed.app !== 'GridLaunch' || !parsed.config || typeof parsed.config !== 'object') {
    return { ok: false, error: 'Unrecognized backup format. Expected GridLaunch schema v1 or v2.' };
  }
  if (parsed.schemaVersion !== 1 && parsed.schemaVersion !== 2) {
    return { ok: false, error: `Unsupported schema version (${String(parsed.schemaVersion)}). Expected 1 or 2.` };
  }

  const c = parsed.config;
  const filterApps = (arr: unknown, fallback: string[]) =>
    Array.isArray(arr)
      ? Array.from(new Set(arr.filter((id): id is string => typeof id === 'string' && KNOWN_APP_IDS.has(id))))
      : fallback;

  const folders = Array.isArray(c.folders)
    ? c.folders
        .filter(
          (f) =>
            f &&
            typeof f.id === 'string' &&
            typeof f.name === 'string' &&
            f.name.trim().length > 0 &&
            Array.isArray(f.appIds)
        )
        .map((f) => ({
          id: f.id,
          name: f.name.trim().slice(0, 28),
          appIds: filterApps(f.appIds, []),
        }))
    : currentState.folders;

  const widgets = sanitizeWidgets(c.widgets, currentState.widgets);
  const thirdPartyCount = widgets.filter((w) => w.isThirdParty).length;

  const nextState: LauncherState = {
    ...currentState,
    schemaVersion: 2,
    theme: VALID_THEMES.includes(c.theme as ThemeMode) ? c.theme! : currentState.theme,
    wallpaperId: KNOWN_WALLPAPERS.has(c.wallpaperId ?? '') ? c.wallpaperId! : currentState.wallpaperId,
    materialYouEnabled:
      typeof c.materialYouEnabled === 'boolean' ? c.materialYouEnabled : currentState.materialYouEnabled,
    drawerSort: VALID_SORTS.includes(c.drawerSort as DrawerSortMode) ? c.drawerSort! : currentState.drawerSort,
    groupByCategory: typeof c.groupByCategory === 'boolean' ? c.groupByCategory : currentState.groupByCategory,
    hideBloatware: typeof c.hideBloatware === 'boolean' ? c.hideBloatware : currentState.hideBloatware,
    grid: {
      columns: clampInt(c.grid?.columns, 4, 6, currentState.grid.columns),
      rows: clampInt(c.grid?.rows, 4, 7, currentState.grid.rows),
      dockSize: clampInt(c.grid?.dockSize, 3, 6, currentState.grid.dockSize),
      showLabels: typeof c.grid?.showLabels === 'boolean' ? c.grid.showLabels : currentState.grid.showLabels,
      showDockLabels:
        typeof c.grid?.showDockLabels === 'boolean' ? c.grid.showDockLabels : currentState.grid.showDockLabels,
      iconShape: VALID_SHAPES.includes(c.grid?.iconShape as IconShape)
        ? c.grid!.iconShape
        : currentState.grid.iconShape,
      iconSize:
        c.grid?.iconSize === 'sm' ||
        c.grid?.iconSize === 'md' ||
        c.grid?.iconSize === 'lg'
          ? c.grid.iconSize
          : currentState.grid.iconSize,
      iconPadding: clampInt(c.grid?.iconPadding, 4, 16, currentState.grid.iconPadding),
      subgridEnabled:
        typeof c.grid?.subgridEnabled === 'boolean'
          ? c.grid.subgridEnabled
          : currentState.grid.subgridEnabled,
      iconNormalization:
        typeof c.grid?.iconNormalization === 'boolean'
          ? c.grid.iconNormalization
          : currentState.grid.iconNormalization,
      labelSize:
        c.grid?.labelSize === 'sm' ||
        c.grid?.labelSize === 'md' ||
        c.grid?.labelSize === 'lg'
          ? c.grid.labelSize
          : currentState.grid.labelSize,
      labelColorMode:
        c.grid?.labelColorMode === 'auto' ||
        c.grid?.labelColorMode === 'white' ||
        c.grid?.labelColorMode === 'dark' ||
        c.grid?.labelColorMode === 'accent'
          ? c.grid.labelColorMode
          : currentState.grid.labelColorMode,
      labelShadow:
        typeof c.grid?.labelShadow === 'boolean'
          ? c.grid.labelShadow
          : currentState.grid.labelShadow,
      labelSingleLine:
        typeof c.grid?.labelSingleLine === 'boolean'
          ? c.grid.labelSingleLine
          : currentState.grid.labelSingleLine,
      fontFamily:
        c.grid?.fontFamily === 'dm-sans' ||
        c.grid?.fontFamily === 'plus-jakarta' ||
        c.grid?.fontFamily === 'system' ||
        c.grid?.fontFamily === 'jetbrains-mono'
          ? c.grid.fontFamily
          : currentState.grid.fontFamily,
      fontScale:
        c.grid?.fontScale === 'compact' ||
        c.grid?.fontScale === 'default' ||
        c.grid?.fontScale === 'large'
          ? c.grid.fontScale
          : currentState.grid.fontScale,
    },
    homeAppIds: filterApps(c.homeAppIds, currentState.homeAppIds),
    dockAppIds: filterApps(c.dockAppIds, currentState.dockAppIds),
    hiddenAppIds: filterApps(c.hiddenAppIds, currentState.hiddenAppIds),
    bloatwareAppIds: filterApps(c.bloatwareAppIds, currentState.bloatwareAppIds),
    lockedAppIds: filterApps(c.lockedAppIds, currentState.lockedAppIds),
    folders,
    widgets,
    labelOverrides:
      c.labelOverrides && typeof c.labelOverrides === 'object'
        ? Object.fromEntries(
            Object.entries(c.labelOverrides)
              .filter(([k, v]) => KNOWN_APP_IDS.has(k) && typeof v === 'string' && v.trim().length > 0)
              .map(([k, v]) => [k, v.trim().slice(0, 24)])
          )
        : currentState.labelOverrides,
    os:
      c.os && typeof c.os === 'object'
        ? {
            ...currentState.os,
            ...c.os,
            accessibilityDisclosureAccepted: currentState.os.accessibilityDisclosureAccepted,
          }
        : currentState.os,
    lastSavedAt: new Date().toISOString(),
  };

  const rebindSuffix =
    thirdPartyCount > 0
      ? ` Note: ${thirdPartyCount} third-party widget(s) may need re-binding on a new device.`
      : '';

  const summary = `Restored ${nextState.grid.columns}×${nextState.grid.rows} grid, ${nextState.dockAppIds.length} dock apps, ${nextState.folders.length} folders, and ${nextState.widgets.length} widgets.${rebindSuffix}`;
  return { ok: true, nextState, summary };
}

export function triggerJsonDownload(filename: string, data: unknown): void {
  const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = filename;
  document.body.appendChild(anchor);
  anchor.click();
  document.body.removeChild(anchor);
  URL.revokeObjectURL(url);
}

export function triggerTextDownload(filename: string, content: string): void {
  const blob = new Blob([content], { type: 'text/plain;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement('a');
  anchor.href = url;
  anchor.download = filename;
  document.body.appendChild(anchor);
  anchor.click();
  document.body.removeChild(anchor);
  URL.revokeObjectURL(url);
}

function clampInt(value: unknown, min: number, max: number, fallback: number): number {
  if (typeof value !== 'number' || !Number.isFinite(value)) return fallback;
  return Math.max(min, Math.min(max, Math.round(value)));
}
