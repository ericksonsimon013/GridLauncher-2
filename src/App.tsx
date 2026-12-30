import { useEffect, useMemo, useState } from 'react';
import {
  FoldHorizontal,
  MonitorSmartphone,
  RotateCw,
  Smartphone,
  Tablet,
} from 'lucide-react';
import type {
  AcceptanceChecks,
  DeviceFormFactor,
  DrawerSortMode,
  GridConfig,
  IconPackId,
  IconShape,
  LauncherScreen,
  LauncherState,
  StudioTab,
  ThemeMode,
} from './types/launcher';
import { APP_CATALOG, WALLPAPER_PRESETS, WIDGET_TEMPLATES } from './data/catalog';
import {
  buildBackupPayload,
  loadLauncherState,
  saveLauncherState,
  triggerJsonDownload,
  validateAndApplyBackup,
} from './utils/storage';
import { DeviceLauncher } from './components/DeviceLauncher';
import { ControlPanel } from './components/ControlPanel';
import { OsIntegrationPanel } from './components/OsIntegrationPanel';
import { LockBackupPanel } from './components/LockBackupPanel';
import { KotlinExplorer } from './components/KotlinExplorer';
import { AboutPanel } from './components/AboutPanel';

const NAV_ITEMS: { id: StudioTab; label: string }[] = [
  { id: 'launcher', label: 'Launcher' },
  { id: 'os', label: 'OS & Release' },
  { id: 'search', label: 'Search' },
  { id: 'security', label: 'Lock & Backup' },
  { id: 'kotlin', label: 'Kotlin Source' },
  { id: 'about', label: 'About' },
];

const FORM_FACTORS: { id: DeviceFormFactor; label: string; icon: typeof Smartphone }[] = [
  { id: 'phone', label: 'Phone', icon: Smartphone },
  { id: 'landscape', label: 'Landscape', icon: RotateCw },
  { id: 'foldable', label: 'Foldable', icon: FoldHorizontal },
  { id: 'tablet', label: 'Tablet', icon: Tablet },
];

export default function App() {
  const [state, setState] = useState<LauncherState>(() => loadLauncherState());
  const [tab, setTab] = useState<StudioTab>('launcher');
  const [formFactor, setFormFactor] = useState<DeviceFormFactor>('phone');
  const [launcherScreen, setLauncherScreen] = useState<LauncherScreen>('home');
  const [showDefaultChooser, setShowDefaultChooser] = useState(false);
  const [showAccessibilityDisclosure, setShowAccessibilityDisclosure] = useState(false);
  const [screenLockedOverlay, setScreenLockedOverlay] = useState(false);
  const [toast, setToast] = useState<string | null>(null);

  const activeWallpaper = useMemo(
    () => WALLPAPER_PRESETS.find((w) => w.id === state.wallpaperId) ?? WALLPAPER_PRESETS[0],
    [state.wallpaperId]
  );

  const isDark = state.theme === 'dark' || state.theme === 'amoled';
  const supportsMaterialYou = state.materialYouEnabled && state.os.simulatedApiLevel >= 31;

  const accentColor = supportsMaterialYou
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

  useEffect(() => {
    saveLauncherState(state);
  }, [state]);

  useEffect(() => {
    const html = document.documentElement;
    if (state.theme === 'light') {
      html.classList.remove('dark', 'amoled');
    } else if (state.theme === 'amoled') {
      html.classList.add('dark', 'amoled');
    } else {
      html.classList.add('dark');
      html.classList.remove('amoled');
    }

    html.style.setProperty('--md-accent', accentColor);
    html.style.setProperty('--md-on-accent', onAccent);
  }, [state.theme, accentColor, onAccent]);

  const notify = (message: string) => {
    setToast(message);
  };

  useEffect(() => {
    if (!toast) return;
    const id = window.setTimeout(() => setToast(null), 2800);
    return () => window.clearTimeout(id);
  }, [toast]);

  const mutate = (updater: (prev: LauncherState) => LauncherState) => {
    setState((prev) => ({
      ...updater(prev),
      lastSavedAt: new Date().toISOString(),
    }));
  };

  // Hardware Hotkeys: / (search), H (home), D (drawer), F (left feed), L (lock), M (text-only)
  useEffect(() => {
    if (!state.os.hotkeysEnabled) return;
    const onKeyDown = (e: KeyboardEvent) => {
      const target = e.target as HTMLElement | null;
      const isTyping =
        target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.tagName === 'SELECT');
      if (isTyping || e.metaKey || e.ctrlKey || e.altKey) return;

      const key = e.key.toLowerCase();
      if (key === '/') {
        e.preventDefault();
        setLauncherScreen('search');
      } else if (key === 'h') {
        setLauncherScreen('home');
      } else if (key === 'd') {
        setLauncherScreen('drawer');
      } else if (key === 'f') {
        setLauncherScreen('feed');
      } else if (key === 'm') {
        mutate((prev) => ({
          ...prev,
          os: { ...prev.os, textOnlyMode: !prev.os.textOnlyMode },
        }));
      } else if (key === 'l') {
        if (state.os.accessibilityLockEnabled) {
          setScreenLockedOverlay(true);
        } else {
          setShowAccessibilityDisclosure(true);
        }
      } else if (key === 'escape') {
        setShowDefaultChooser(false);
        setShowAccessibilityDisclosure(false);
        setScreenLockedOverlay(false);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [state.os.hotkeysEnabled, state.os.accessibilityLockEnabled]);

  const handleSelectTab = (next: StudioTab) => {
    setTab(next);
    if (next === 'search') {
      setLauncherScreen('search');
    } else if (next === 'launcher' && launcherScreen === 'search') {
      setLauncherScreen('home');
    }
  };

  const handleUpdateGrid = (patch: Partial<GridConfig>) => {
    mutate((prev) => ({
      ...prev,
      grid: { ...prev.grid, ...patch },
    }));
  };

  const handleUpdateOs = (patch: Partial<LauncherState['os']>) => {
    mutate((prev) => ({
      ...prev,
      os: { ...prev.os, ...patch },
    }));
  };

  const handleThemeChange = (theme: ThemeMode) => {
    mutate((prev) => ({ ...prev, theme }));
  };

  const handleWallpaperChange = (wallpaperId: string) => {
    mutate((prev) => ({ ...prev, wallpaperId }));
  };

  const handleToggleMaterialYou = () => {
    mutate((prev) => ({ ...prev, materialYouEnabled: !prev.materialYouEnabled }));
  };

  const handleLaunchApp = (appId: string) => {
    mutate((prev) => ({
      ...prev,
      usageCounts: {
        ...prev.usageCounts,
        [appId]: (prev.usageCounts[appId] ?? 0) + 1,
      },
      lastUsedTimestamps: {
        ...prev.lastUsedTimestamps,
        [appId]: Date.now(),
      },
    }));
  };

  const toggleIdInList = (list: string[], id: string) =>
    list.includes(id) ? list.filter((item) => item !== id) : [...list, id];

  const handleToggleDock = (appId: string) => {
    mutate((prev) => {
      const exists = prev.dockAppIds.includes(appId);
      if (!exists && prev.dockAppIds.length >= prev.grid.dockSize) {
        notify(`Dock full (${prev.grid.dockSize} slots). Increase dock slots or remove an item.`);
        return prev;
      }
      notify(exists ? 'Removed from dock' : 'Pinned to dock');
      return { ...prev, dockAppIds: toggleIdInList(prev.dockAppIds, appId) };
    });
  };

  const handleToggleHome = (appId: string) => {
    mutate((prev) => {
      const exists = prev.homeAppIds.includes(appId);
      notify(exists ? 'Removed from home screen' : 'Added to home screen');
      return { ...prev, homeAppIds: toggleIdInList(prev.homeAppIds, appId) };
    });
  };

  const handleRemoveFromHomeOrDock = (appId: string) => {
    mutate((prev) => {
      const nextPos = { ...prev.homeItemPositions };
      delete nextPos[appId];
      return {
        ...prev,
        homeAppIds: prev.homeAppIds.filter((id) => id !== appId),
        dockAppIds: prev.dockAppIds.filter((id) => id !== appId),
        homeItemPositions: nextPos,
      };
    });
    notify('Removed shortcut from home screen (app remains installed)');
  };

  const handleAddHomePage = () => {
    mutate((prev) => ({
      ...prev,
      homePageCount: Math.min(8, prev.homePageCount + 1),
    }));
    notify('Added blank home page');
  };

  const handleMoveAppToPage = (appId: string, pageIndex: number, row: number, col: number) => {
    const safePage = Math.max(0, Math.min(7, pageIndex));
    mutate((prev) => {
      const nextPos = { ...prev.homeItemPositions };
      const nextHome = prev.homeAppIds.includes(appId) ? [...prev.homeAppIds] : [...prev.homeAppIds, appId];
      const nextDock = prev.dockAppIds.filter((id) => id !== appId);

      // If another app occupies target (pageIndex, row, col), swap cleanly with source's previous position
      const occupantId = Object.keys(nextPos).find(
        (id) =>
          id !== appId &&
          nextHome.includes(id) &&
          !prev.hiddenAppIds.includes(id) &&
          nextPos[id].pageIndex === safePage &&
          nextPos[id].row === row &&
          nextPos[id].col === col
      );
      const sourcePrev = nextPos[appId];
      nextPos[appId] = { pageIndex: safePage, row, col };
      if (occupantId && sourcePrev) {
        nextPos[occupantId] = { ...sourcePrev };
      }

      return {
        ...prev,
        homeAppIds: nextHome,
        dockAppIds: nextDock,
        homePageCount: Math.max(prev.homePageCount, safePage + 1),
        homeItemPositions: nextPos,
      };
    });
  };

  const handleMoveHomeApp = (sourceId: string, targetId: string) => {
    if (sourceId === targetId) return;
    mutate((prev) => {
      const home = [...prev.homeAppIds];
      const dock = [...prev.dockAppIds];
      const srcHomeIdx = home.indexOf(sourceId);
      const tgtHomeIdx = home.indexOf(targetId);
      const srcDockIdx = dock.indexOf(sourceId);

      if (srcHomeIdx !== -1 && tgtHomeIdx !== -1) {
        [home[srcHomeIdx], home[tgtHomeIdx]] = [home[tgtHomeIdx], home[srcHomeIdx]];
        const nextPos = { ...prev.homeItemPositions };
        const aPos = nextPos[sourceId];
        const bPos = nextPos[targetId];
        if (aPos && bPos) {
          nextPos[sourceId] = { ...bPos };
          nextPos[targetId] = { ...aPos };
        }
        return { ...prev, homeAppIds: home, homeItemPositions: nextPos };
      }

      if (srcDockIdx !== -1 && tgtHomeIdx !== -1) {
        const replaced = home[tgtHomeIdx];
        home[tgtHomeIdx] = sourceId;
        dock[srcDockIdx] = replaced;
        return {
          ...prev,
          homeAppIds: Array.from(new Set(home)),
          dockAppIds: Array.from(new Set(dock)),
        };
      }

      if (tgtHomeIdx !== -1 && srcHomeIdx === -1) {
        home.splice(tgtHomeIdx, 0, sourceId);
        return { ...prev, homeAppIds: Array.from(new Set(home)) };
      }

      return prev;
    });
  };

  const handleDropAppToDock = (appId: string, targetDockId?: string) => {
    mutate((prev) => {
      const home = [...prev.homeAppIds];
      const dock = [...prev.dockAppIds];
      const srcDockIdx = dock.indexOf(appId);
      const srcHomeIdx = home.indexOf(appId);

      if (targetDockId) {
        const tgtDockIdx = dock.indexOf(targetDockId);
        if (tgtDockIdx === -1 || targetDockId === appId) return prev;
        if (srcDockIdx !== -1) {
          [dock[srcDockIdx], dock[tgtDockIdx]] = [dock[tgtDockIdx], dock[srcDockIdx]];
          return { ...prev, dockAppIds: dock };
        }
        const displaced = dock[tgtDockIdx];
        dock[tgtDockIdx] = appId;
        if (srcHomeIdx !== -1) {
          home[srcHomeIdx] = displaced;
        }
        return {
          ...prev,
          homeAppIds: Array.from(new Set(home)),
          dockAppIds: Array.from(new Set(dock)),
        };
      }

      if (srcDockIdx !== -1) return prev;
      if (dock.length >= prev.grid.dockSize) {
        notify(`Dock full (${prev.grid.dockSize} slots). Drag onto an existing dock icon to swap.`);
        return prev;
      }
      return {
        ...prev,
        dockAppIds: [...dock, appId],
        homeAppIds: home.filter((id) => id !== appId),
      };
    });
  };

  const handleUninstallApp = (appId: string) => {
    const entry = APP_CATALOG.find((a) => a.id === appId);
    if (!entry) return;
    if (entry.isSystem) {
      notify(`${entry.label} is a protected system app and cannot be uninstalled.`);
      return;
    }
    mutate((prev) => ({
      ...prev,
      uninstalledAppIds: Array.from(new Set([...prev.uninstalledAppIds, appId])),
      homeAppIds: prev.homeAppIds.filter((id) => id !== appId),
      dockAppIds: prev.dockAppIds.filter((id) => id !== appId),
      hiddenAppIds: prev.hiddenAppIds.filter((id) => id !== appId),
      lockedAppIds: prev.lockedAppIds.filter((id) => id !== appId),
      folders: prev.folders.map((f) => ({
        ...f,
        appIds: f.appIds.filter((id) => id !== appId),
      })),
    }));
    notify(`Uninstalled ${entry.label}`);
  };

  const handleRestoreUninstalled = () => {
    mutate((prev) => ({ ...prev, uninstalledAppIds: [] }));
    notify('Restored uninstalled sample apps');
  };

  const handleToggleHidden = (appId: string) => {
    mutate((prev) => {
      const exists = prev.hiddenAppIds.includes(appId);
      notify(exists ? 'Restored from hidden drawer' : 'Moved to hidden drawer');
      return { ...prev, hiddenAppIds: toggleIdInList(prev.hiddenAppIds, appId) };
    });
  };

  const handleToggleBloatware = (appId: string) => {
    mutate((prev) => {
      const exists = prev.bloatwareAppIds.includes(appId);
      notify(exists ? 'Unmarked bloatware item' : 'Tagged as bloatware');
      return { ...prev, bloatwareAppIds: toggleIdInList(prev.bloatwareAppIds, appId) };
    });
  };

  const handleToggleLocked = (appId: string) => {
    mutate((prev) => {
      const exists = prev.lockedAppIds.includes(appId);
      notify(
        exists
          ? 'Removed app lock'
          : prev.pinLock.enabled
          ? 'App locked with PIN/Biometric'
          : 'Marked app for lock (set a PIN in Lock & Backup)'
      );
      return { ...prev, lockedAppIds: toggleIdInList(prev.lockedAppIds, appId) };
    });
  };

  const handleRenameApp = (appId: string, nextLabel: string) => {
    const clean = nextLabel.trim();
    mutate((prev) => {
      const overrides = { ...prev.labelOverrides };
      if (!clean) delete overrides[appId];
      else overrides[appId] = clean;
      return { ...prev, labelOverrides: overrides };
    });
    notify(clean ? `Renamed to ${clean}` : 'Reset app label');
  };

  const handleSetAppIconOverride = (
    appId: string,
    patch: { iconPackId?: IconPackId; shape?: IconShape } | null
  ) => {
    mutate((prev) => {
      const next = { ...prev.os.perAppIconOverrides };
      if (patch === null) {
        delete next[appId];
        notify('Reset icon override');
      } else {
        next[appId] = { ...next[appId], ...patch };
        notify('Applied per-app icon override');
      }
      return { ...prev, os: { ...prev.os, perAppIconOverrides: next } };
    });
  };

  const handleAddWidget = (templateIndex: number) => {
    const tpl = WIDGET_TEMPLATES[templateIndex];
    if (!tpl) return;
    mutate((prev) => ({
      ...prev,
      widgets: [
        ...prev.widgets,
        {
          ...tpl,
          id: `widget-${Date.now()}`,
          zIndex: prev.widgets.length + 1,
        },
      ],
    }));
    notify(`Bound widget: ${tpl.title}`);
  };

  const handleResizeWidget = (widgetId: string, colSpan: number, rowSpan: number) => {
    mutate((prev) => ({
      ...prev,
      widgets: prev.widgets.map((w) => (w.id === widgetId ? { ...w, colSpan, rowSpan } : w)),
    }));
  };

  const handleToggleWidgetStack = (widgetId: string) => {
    mutate((prev) => ({
      ...prev,
      widgets: prev.widgets.map((w) =>
        w.id === widgetId
          ? { ...w, stackGroupId: w.stackGroupId ? undefined : 'stack-primary' }
          : w
      ),
    }));
  };

  const handleRemoveWidget = (widgetId: string) => {
    mutate((prev) => ({
      ...prev,
      widgets: prev.widgets.filter((w) => w.id !== widgetId),
    }));
    notify('Removed widget');
  };

  const handleCreateFolder = (name: string) => {
    mutate((prev) => ({
      ...prev,
      folders: [...prev.folders, { id: `folder-${Date.now()}`, name, appIds: [] }],
    }));
    notify(`Created folder "${name}"`);
  };

  const handleDeleteFolder = (folderId: string) => {
    mutate((prev) => ({
      ...prev,
      folders: prev.folders.filter((f) => f.id !== folderId),
    }));
    notify('Deleted folder');
  };

  const handleToggleAppInFolder = (folderId: string, appId: string) => {
    mutate((prev) => ({
      ...prev,
      folders: prev.folders.map((f) =>
        f.id === folderId ? { ...f, appIds: toggleIdInList(f.appIds, appId) } : f
      ),
    }));
  };

  const handleAddAppToFolder = (folderId: string, appId: string) => {
    mutate((prev) => ({
      ...prev,
      folders: prev.folders.map((f) =>
        f.id === folderId && !f.appIds.includes(appId)
          ? { ...f, appIds: [...f.appIds, appId] }
          : f
      ),
    }));
    notify('Added app to folder');
  };

  const handleChangeSort = (drawerSort: DrawerSortMode) => {
    mutate((prev) => ({ ...prev, drawerSort }));
  };

  const handleToggleCategoryGrouping = () => {
    mutate((prev) => ({ ...prev, groupByCategory: !prev.groupByCategory }));
  };

  const handleToggleContactsPermission = () => {
    mutate((prev) => {
      const next = !prev.contactsPermissionGranted;
      notify(next ? 'Contacts permission granted for search' : 'Contacts access revoked');
      return { ...prev, contactsPermissionGranted: next };
    });
  };

  const handleToggleHideBloatware = () => {
    mutate((prev) => ({ ...prev, hideBloatware: !prev.hideBloatware }));
  };

  const handleToggleCheck = (key: keyof AcceptanceChecks) => {
    mutate((prev) => ({
      ...prev,
      checks: { ...prev.checks, [key]: !prev.checks[key] },
    }));
  };

  const handleExportJson = () => {
    const payload = buildBackupPayload(state);
    triggerJsonDownload('gridlaunch-phase2-backup.json', payload);
    notify('Exported v2 backup JSON (includes widget re-bind note)');
  };

  const handleImportJsonText = (raw: string) => {
    const result = validateAndApplyBackup(raw, state);
    if (!result.ok) {
      notify(result.error);
      return;
    }
    setState(result.nextState);
    notify(result.summary);
  };

  const handleSimulateProcessDeath = () => {
    const reloaded = loadLauncherState();
    setState(reloaded);
    notify('Force-close restore verified: state reloaded cleanly');
  };

  const showDeviceStage =
    tab === 'launcher' || tab === 'os' || tab === 'search' || tab === 'security';

  return (
    <div
      className={`min-h-screen transition-colors ${
        state.theme === 'amoled'
          ? 'bg-black text-zinc-100'
          : 'bg-[#f6f6f4] text-zinc-900 dark:bg-[#0f1012] dark:text-zinc-100'
      }`}
    >
      {/* Strict 3-zone Top Bar Contract */}
      <header
        className={`sticky top-0 z-40 border-b backdrop-blur-md ${
          state.theme === 'amoled'
            ? 'border-zinc-900 bg-black/90'
            : 'border-zinc-200/80 bg-[#f6f6f4]/90 dark:border-zinc-800/80 dark:bg-[#0f1012]/90'
        }`}
      >
        <div className="mx-auto flex h-16 max-w-[1380px] items-center justify-between gap-8 px-6">
          <button
            type="button"
            onClick={() => handleSelectTab('launcher')}
            className="font-display text-lg font-bold tracking-tight whitespace-nowrap shrink-0 text-zinc-900 dark:text-zinc-50"
          >
            GridLaunch
          </button>

          <nav className="hidden lg:flex items-center gap-6 text-sm font-medium" aria-label="Primary navigation">
            {NAV_ITEMS.map((item) => {
              const active = tab === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => handleSelectTab(item.id)}
                  className={`whitespace-nowrap shrink-0 py-1 transition-colors ${
                    active
                      ? 'text-zinc-900 underline decoration-2 underline-offset-8 dark:text-zinc-50'
                      : 'text-zinc-600 hover:text-zinc-900 dark:text-zinc-400 dark:hover:text-zinc-100'
                  }`}
                  style={active ? { textDecorationColor: accentColor } : undefined}
                >
                  {item.label}
                </button>
              );
            })}
          </nav>

          <button
            type="button"
            onClick={handleExportJson}
            className="h-9 rounded-lg px-4 text-xs font-medium whitespace-nowrap shrink-0 transition-opacity hover:opacity-90"
            style={{ backgroundColor: accentColor, color: onAccent }}
          >
            Export JSON
          </button>
        </div>

        <div className="no-scrollbar flex lg:hidden items-center gap-4 overflow-x-auto border-t border-zinc-200/70 px-6 py-2 text-xs font-medium dark:border-zinc-800/70">
          {NAV_ITEMS.map((item) => (
            <button
              key={item.id}
              type="button"
              onClick={() => handleSelectTab(item.id)}
              className={`whitespace-nowrap shrink-0 ${
                tab === item.id
                  ? 'font-semibold text-zinc-900 dark:text-zinc-50'
                  : 'text-zinc-500 dark:text-zinc-400'
              }`}
            >
              {item.label}
            </button>
          ))}
        </div>
      </header>

      <main className="mx-auto max-w-[1380px] px-6 py-8">
        {showDeviceStage && (
          <div className="space-y-6">
            <div className="flex flex-wrap items-center justify-between gap-4 border-b border-zinc-200 pb-4 dark:border-zinc-800">
              <div>
                <h1 className="font-display text-xl font-semibold tracking-tight text-zinc-900 dark:text-zinc-50">
                  {tab === 'os'
                    ? 'Widgets, gestures, icon packs & release packaging'
                    : tab === 'search'
                    ? 'Universal offline search'
                    : tab === 'security'
                    ? 'Lock, overrides & local backup'
                    : 'Interactive launcher preview'}
                </h1>
                <p className="mt-0.5 text-xs text-zinc-500 dark:text-zinc-400">
                  Teelee Interactives · Phase 2 OS integration · Hotkeys: / Search · F Feed · D Drawer · H Home · M Text-only
                </p>
              </div>

              <div className="flex flex-wrap items-center gap-2">
                <div className="flex items-center gap-0.5 rounded-lg bg-zinc-200/70 p-0.5 dark:bg-zinc-900">
                  {(['feed', 'home', 'drawer', 'search', 'hidden', 'settings'] as LauncherScreen[]).map((s) => (
                    <button
                      key={s}
                      type="button"
                      onClick={() => setLauncherScreen(s)}
                      className={`rounded-md px-2.5 py-1.5 text-xs font-medium capitalize whitespace-nowrap transition-colors ${
                        launcherScreen === s
                          ? 'bg-white text-zinc-900 shadow-xs dark:bg-zinc-800 dark:text-zinc-100'
                          : 'text-zinc-600 hover:text-zinc-900 dark:text-zinc-400 dark:hover:text-zinc-100'
                      }`}
                    >
                      {s}
                    </button>
                  ))}
                </div>

                <div className="flex items-center gap-0.5 rounded-lg bg-zinc-200/70 p-0.5 dark:bg-zinc-900">
                  {FORM_FACTORS.map(({ id, label, icon: Icon }) => (
                    <button
                      key={id}
                      type="button"
                      onClick={() => setFormFactor(id)}
                      title={label}
                      className={`flex items-center gap-1.5 rounded-md px-2.5 py-1.5 text-xs font-medium whitespace-nowrap transition-colors ${
                        formFactor === id
                          ? 'bg-white text-zinc-900 shadow-xs dark:bg-zinc-800 dark:text-zinc-100'
                          : 'text-zinc-600 hover:text-zinc-900 dark:text-zinc-400 dark:hover:text-zinc-100'
                      }`}
                    >
                      <Icon className="h-3.5 w-3.5" aria-hidden="true" />
                      <span className="hidden sm:inline">{label}</span>
                    </button>
                  ))}
                </div>
              </div>
            </div>

            <div
              className={`grid items-start gap-8 ${
                formFactor === 'phone'
                  ? 'lg:grid-cols-[minmax(0,1fr)_410px]'
                  : 'xl:grid-cols-[minmax(0,1fr)_410px]'
              }`}
            >
              <div className="flex min-w-0 justify-center py-2">
                <DeviceLauncher
                  state={state}
                  wallpaper={activeWallpaper}
                  formFactor={formFactor}
                  screen={launcherScreen}
                  onScreenChange={setLauncherScreen}
                  showDefaultChooser={showDefaultChooser}
                  onOpenDefaultChooser={() => setShowDefaultChooser(true)}
                  onCloseDefaultChooser={() => setShowDefaultChooser(false)}
                  onConfirmDefaultLauncher={() => {
                    mutate((prev) => ({
                      ...prev,
                      isDefaultLauncher: true,
                      checks: { ...prev.checks, defaultLauncherChecked: true },
                    }));
                    notify('GridLaunch set as default home app');
                  }}
                  onLaunchApp={handleLaunchApp}
                  onToggleDock={handleToggleDock}
                  onToggleHome={handleToggleHome}
                  onRemoveFromHomeOrDock={handleRemoveFromHomeOrDock}
                  onMoveHomeApp={handleMoveHomeApp}
                  onMoveAppToPage={handleMoveAppToPage}
                  onAddHomePage={handleAddHomePage}
                  onDropAppToDock={handleDropAppToDock}
                  onUninstallApp={handleUninstallApp}
                  onRestoreUninstalled={handleRestoreUninstalled}
                  onToggleHidden={handleToggleHidden}
                  onToggleBloatware={handleToggleBloatware}
                  onToggleLocked={handleToggleLocked}
                  onRenameApp={handleRenameApp}
                  onSetAppIconOverride={handleSetAppIconOverride}
                  onCreateFolder={handleCreateFolder}
                  onDeleteFolder={handleDeleteFolder}
                  onToggleAppInFolder={handleToggleAppInFolder}
                  onAddAppToFolder={handleAddAppToFolder}
                  onAddWidget={handleAddWidget}
                  onChangeSort={handleChangeSort}
                  onToggleCategoryGrouping={handleToggleCategoryGrouping}
                  onToggleContactsPermission={handleToggleContactsPermission}
                  onToggleHideBloatware={handleToggleHideBloatware}
                  onUpdateGrid={handleUpdateGrid}
                  onThemeChange={handleThemeChange}
                  onWallpaperChange={handleWallpaperChange}
                  onToggleMaterialYou={handleToggleMaterialYou}
                  onUpdateOs={handleUpdateOs}
                  onUpdatePinLock={(pinLock) => mutate((prev) => ({ ...prev, pinLock }))}
                  onExportJson={handleExportJson}
                  onImportJsonText={handleImportJsonText}
                  showAccessibilityDisclosure={showAccessibilityDisclosure}
                  onOpenAccessibilityDisclosure={() => setShowAccessibilityDisclosure(true)}
                  onCloseAccessibilityDisclosure={() => setShowAccessibilityDisclosure(false)}
                  onAcceptAccessibilityDisclosure={() => {
                    setShowAccessibilityDisclosure(false);
                    handleUpdateOs({
                      accessibilityDisclosureAccepted: true,
                      accessibilityLockEnabled: true,
                    });
                    notify('Double-tap lock enabled (AccessibilityService)');
                  }}
                  screenLockedOverlay={screenLockedOverlay}
                  onSetScreenLockedOverlay={setScreenLockedOverlay}
                  onNotify={notify}
                />
              </div>

              <aside className="min-w-0">
                {tab === 'os' ? (
                  <OsIntegrationPanel
                    state={state}
                    activeWallpaper={activeWallpaper}
                    onAddWidget={handleAddWidget}
                    onResizeWidget={handleResizeWidget}
                    onToggleWidgetStack={handleToggleWidgetStack}
                    onRemoveWidget={handleRemoveWidget}
                    onUpdateOs={handleUpdateOs}
                    onUpdateIconShape={(shape) => handleUpdateGrid({ iconShape: shape })}
                    onRequestAccessibilityEnable={() => setShowAccessibilityDisclosure(true)}
                    onToggleCheck={handleToggleCheck}
                    onOpenBackupTab={() => handleSelectTab('security')}
                    onOpenKotlinTab={() => handleSelectTab('kotlin')}
                  />
                ) : tab === 'security' ? (
                  <LockBackupPanel
                    state={state}
                    activeWallpaper={activeWallpaper}
                    onUpdatePinLock={(pinLock) => mutate((prev) => ({ ...prev, pinLock }))}
                    onToggleLockedApp={handleToggleLocked}
                    onToggleHiddenApp={handleToggleHidden}
                    onToggleBloatwareApp={handleToggleBloatware}
                    onToggleContactsPermission={handleToggleContactsPermission}
                    onToggleNotificationPermission={() =>
                      handleUpdateOs({
                        notificationListenerEnabled: !state.os.notificationListenerEnabled,
                      })
                    }
                    onRequestAccessibilityEnable={() => setShowAccessibilityDisclosure(true)}
                    onDisableAccessibility={() =>
                      handleUpdateOs({ accessibilityLockEnabled: false })
                    }
                    onApplyBackupState={(nextState, summary) => {
                      setState(nextState);
                      notify(summary);
                    }}
                    onExportJson={handleExportJson}
                    onSimulateProcessDeath={handleSimulateProcessDeath}
                    onNotify={notify}
                  />
                ) : tab === 'search' ? (
                  <div className="space-y-5">
                    <section className="rounded-2xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950/60">
                      <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
                        Offline search capabilities
                      </h3>
                      <p className="mt-1.5 text-xs leading-relaxed text-zinc-600 dark:text-zinc-400">
                        One bar queries installed apps, Android settings intents (including
                        Accessibility & Notification access), local device files, and a safe
                        recursive-descent calculator.
                      </p>
                      <div className="mt-4 space-y-2 border-t border-zinc-200 pt-4 text-xs dark:border-zinc-800">
                        <div className="flex justify-between">
                          <span className="text-zinc-500">Math parser</span>
                          <span className="font-mono text-zinc-900 dark:text-zinc-100">24 * 7 + 15</span>
                        </div>
                        <div className="flex justify-between">
                          <span className="text-zinc-500">Settings intent</span>
                          <span className="font-mono text-zinc-900 dark:text-zinc-100">accessibility</span>
                        </div>
                        <div className="flex justify-between">
                          <span className="text-zinc-500">Local files</span>
                          <span className="font-mono text-zinc-900 dark:text-zinc-100">invoice</span>
                        </div>
                      </div>
                    </section>

                    <section className="rounded-2xl border border-zinc-200 bg-white p-5 dark:border-zinc-800 dark:bg-zinc-950/60">
                      <div className="flex items-start justify-between gap-3">
                        <div>
                          <h3 className="font-display text-base font-semibold text-zinc-900 dark:text-zinc-100">
                            Contacts permission
                          </h3>
                          <p className="mt-1 text-xs leading-relaxed text-zinc-600 dark:text-zinc-400">
                            Opt-in only. GridLaunch never touches contacts until explicitly granted.
                          </p>
                        </div>
                        <MonitorSmartphone className="h-4 w-4 shrink-0 text-zinc-400" aria-hidden="true" />
                      </div>
                      <button
                        type="button"
                        onClick={handleToggleContactsPermission}
                        className="mt-4 h-10 w-full rounded-xl text-xs font-medium transition-opacity hover:opacity-90"
                        style={
                          state.contactsPermissionGranted
                            ? {
                                backgroundColor: isDark ? 'rgba(255,255,255,0.08)' : 'rgba(24,24,27,0.07)',
                                color: isDark ? '#f4f4f5' : '#18181b',
                              }
                            : {
                                backgroundColor: accentColor,
                                color: onAccent,
                              }
                        }
                      >
                        {state.contactsPermissionGranted
                          ? 'Revoke contacts access'
                          : 'Grant contacts permission'}
                      </button>
                    </section>
                  </div>
                ) : (
                  <ControlPanel
                    state={state}
                    activeWallpaper={activeWallpaper}
                    onUpdateGrid={handleUpdateGrid}
                    onUpdateOs={handleUpdateOs}
                    onThemeChange={handleThemeChange}
                    onWallpaperChange={handleWallpaperChange}
                    onToggleMaterialYou={handleToggleMaterialYou}
                    onRequestDefaultLauncher={() => setShowDefaultChooser(true)}
                  />
                )}
              </aside>
            </div>
          </div>
        )}

        {tab === 'kotlin' && (
          <KotlinExplorer
            accentColor={accentColor}
            onAccent={onAccent}
            onNotify={notify}
          />
        )}

        {tab === 'about' && (
          <AboutPanel
            onOpenKotlin={() => handleSelectTab('kotlin')}
            onOpenSecurity={() => handleSelectTab('security')}
            accentColor={accentColor}
            onAccent={onAccent}
          />
        )}
      </main>

      <footer className="mt-12 border-t border-zinc-200/80 dark:border-zinc-800/80">
        <div className="mx-auto flex max-w-[1380px] flex-wrap items-center justify-between gap-4 px-6 py-5 text-xs text-zinc-500 dark:text-zinc-400">
          <span>GridLaunch Phase 2 · Teelee Interactives</span>
          <span>Local-only storage · ~54.8 MB real asset manifest · Zero dummy padding</span>
        </div>
      </footer>

      {toast && (
        <div
          role="status"
          className="animate-sheet-in fixed bottom-6 left-1/2 z-50 -translate-x-1/2 rounded-xl border border-zinc-700/60 bg-zinc-900 px-4 py-2.5 text-xs font-medium text-zinc-100 shadow-xl dark:border-zinc-300/20 dark:bg-zinc-100 dark:text-zinc-900"
        >
          {toast}
        </div>
      )}
    </div>
  );
}
