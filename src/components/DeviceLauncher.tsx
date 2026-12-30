import { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowLeft,
  BatteryFull,
  Bell,
  Calculator,
  CalendarDays,
  Check,
  ChevronRight,
  Circle,
  Clock,
  CloudSun,
  Copy,
  FileText,
  Fingerprint,
  Folder,
  FolderPlus,
  Grid,
  Home,
  Info,
  Layers,
  Lock,
  MoreHorizontal,
  Pause,
  Play,
  Plus,
  Rss,
  Search,
  Send,
  Settings,
  Shield,
  Signal,
  SkipBack,
  SkipForward,
  Square,
  Trash2,
  Unlock,
  UserCheck,
  Users,
  Wifi,
  X,
} from 'lucide-react';
import type {
  AppCategory,
  AppEntry,
  CustomFolder,
  DeviceFormFactor,
  DrawerSortMode,
  GridConfig,
  IconPackId,
  IconShape,
  LauncherScreen,
  LauncherState,
  PinLockConfig,
  SettingsShortcut,
  ThemeMode,
  WallpaperPreset,
  WallpaperTarget,
  WidgetInstance,
} from '../types/launcher';
import {
  APP_CATALOG,
  DEMO_CONTACTS,
  ICON_PACK_PRESETS,
  LOCAL_FILES,
  OFFLINE_MEDIA_TRACKS,
  OFFLINE_RSS_FEED,
  SAMPLE_NOTIFICATIONS,
  SETTINGS_SHORTCUTS,
} from '../data/catalog';
import { evaluateMathExpression } from '../utils/calculator';
import { evaluateUnitConversion } from '../utils/unitConverter';
import { verifyPin } from '../utils/crypto';
import { AppIconBadge, resolveGlyph } from './AppIconGlyph';
import { LauncherSettingsScreen } from './LauncherSettingsScreen';
import { HiddenVaultScreen } from './HiddenVaultScreen';
import { CustomPinLockView } from './CustomPinLockView';
import { SplitPanelsOverlay, type ActiveSplitPanel } from './SplitPanelsOverlay';
import {
  AppInfoView,
  HomeMenuSheet,
  PermissionsGuideModal,
  UninstallConfirmDialog,
  WallpaperPickerSheet,
  WidgetPickerSheet,
} from './DeviceOverlays';

interface DeviceLauncherProps {
  state: LauncherState;
  wallpaper: WallpaperPreset;
  formFactor: DeviceFormFactor;
  screen: LauncherScreen;
  onScreenChange: (screen: LauncherScreen) => void;
  showDefaultChooser: boolean;
  onOpenDefaultChooser: () => void;
  onCloseDefaultChooser: () => void;
  onConfirmDefaultLauncher: () => void;
  onLaunchApp: (appId: string) => void;
  onToggleDock: (appId: string) => void;
  onToggleHome: (appId: string) => void;
  onRemoveFromHomeOrDock: (appId: string) => void;
  onMoveHomeApp: (sourceId: string, targetId: string) => void;
  onMoveAppToPage: (appId: string, pageIndex: number, row: number, col: number) => void;
  onAddHomePage: () => void;
  onDropAppToDock: (appId: string, targetDockId?: string) => void;
  onUninstallApp: (appId: string) => void;
  onRestoreUninstalled: () => void;
  onToggleHidden: (appId: string) => void;
  onToggleBloatware: (appId: string) => void;
  onToggleLocked: (appId: string) => void;
  onRenameApp: (appId: string, nextLabel: string) => void;
  onSetAppIconOverride: (appId: string, patch: { iconPackId?: IconPackId; shape?: IconShape } | null) => void;
  onCreateFolder: (name: string) => void;
  onDeleteFolder: (folderId: string) => void;
  onToggleAppInFolder: (folderId: string, appId: string) => void;
  onAddAppToFolder: (folderId: string, appId: string) => void;
  onAddWidget: (templateIndex: number) => void;
  onChangeSort: (sort: DrawerSortMode) => void;
  onToggleCategoryGrouping: () => void;
  onToggleContactsPermission: () => void;
  onToggleHideBloatware: () => void;
  onUpdateGrid: (patch: Partial<GridConfig>) => void;
  onThemeChange: (theme: ThemeMode) => void;
  onWallpaperChange: (wallpaperId: string) => void;
  onToggleMaterialYou: () => void;
  onUpdateOs: (patch: Partial<LauncherState['os']>) => void;
  onUpdatePinLock: (pinLock: PinLockConfig) => void;
  onExportJson: () => void;
  onImportJsonText: (raw: string) => void;
  showAccessibilityDisclosure: boolean;
  onOpenAccessibilityDisclosure: () => void;
  onCloseAccessibilityDisclosure: () => void;
  onAcceptAccessibilityDisclosure: () => void;
  screenLockedOverlay: boolean;
  onSetScreenLockedOverlay: (locked: boolean) => void;
  onNotify: (message: string) => void;
}

const ALPHABET = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'.split('');

const FRAME_DIMENSIONS: Record<DeviceFormFactor, { outer: string; aspect: string; label: string }> = {
  phone: { outer: 'w-full max-w-[368px]', aspect: 'h-[720px]', label: 'Phone Portrait · 368×720' },
  landscape: { outer: 'w-full max-w-[680px]', aspect: 'h-[400px]', label: 'Phone Landscape · 680×400' },
  foldable: { outer: 'w-full max-w-[640px]', aspect: 'h-[580px]', label: 'Foldable Unfolded · 640×580' },
  tablet: { outer: 'w-full max-w-[780px]', aspect: 'h-[540px]', label: 'Tablet · 780×540' },
};

export function DeviceLauncher(props: DeviceLauncherProps) {
  const {
    state,
    wallpaper,
    formFactor,
    screen,
    onScreenChange,
    showDefaultChooser,
    onOpenDefaultChooser,
    onCloseDefaultChooser,
    onConfirmDefaultLauncher,
    onLaunchApp,
    onToggleDock,
    onToggleHome,
    onRemoveFromHomeOrDock,
    onMoveHomeApp,
    onMoveAppToPage,
    onAddHomePage,
    onDropAppToDock,
    onUninstallApp,
    onRestoreUninstalled,
    onToggleHidden,
    onToggleBloatware,
    onToggleLocked,
    onRenameApp,
    onSetAppIconOverride,
    onCreateFolder,
    onDeleteFolder,
    onToggleAppInFolder,
    onAddAppToFolder,
    onAddWidget,
    onChangeSort,
    onToggleCategoryGrouping,
    onToggleContactsPermission,
    onToggleHideBloatware,
    onUpdateGrid,
    onThemeChange,
    onWallpaperChange,
    onToggleMaterialYou,
    onUpdateOs,
    onUpdatePinLock,
    onExportJson,
    onImportJsonText,
    showAccessibilityDisclosure,
    onOpenAccessibilityDisclosure,
    onCloseAccessibilityDisclosure,
    onAcceptAccessibilityDisclosure,
    screenLockedOverlay,
    onSetScreenLockedOverlay,
    onNotify,
  } = props;

  const [clockNow, setClockNow] = useState(() => new Date());
  const [searchQuery, setSearchQuery] = useState('');
  const [copiedCalc, setCopiedCalc] = useState(false);
  const [activeLetter, setActiveLetter] = useState<string | null>(null);
  const [openFolderId, setOpenFolderId] = useState<string | null>(null);
  const [newFolderOpen, setNewFolderOpen] = useState(false);
  const [newFolderName, setNewFolderName] = useState('');
  const [contextAppId, setContextAppId] = useState<string | null>(null);
  const [contextSource, setContextSource] = useState<'home' | 'dock' | 'drawer'>('home');
  const [renameDraft, setRenameDraft] = useState('');
  const [launchedApp, setLaunchedApp] = useState<AppEntry | null>(null);
  const [launchedShortcut, setLaunchedShortcut] = useState<SettingsShortcut | null>(null);
  const [activeStackIndex, setActiveStackIndex] = useState(0);
  const [replyDrafts, setReplyDrafts] = useState<Record<string, string>>({});
  const [timerSnoozedIds, setTimerSnoozedIds] = useState<string[]>([]);

  // New core launcher overlays
  const [homeMenuOpen, setHomeMenuOpen] = useState(false);
  const [wallpaperPickerOpen, setWallpaperPickerOpen] = useState(false);
  const [widgetPickerOpen, setWidgetPickerOpen] = useState(false);
  const [permissionsGuideOpen, setPermissionsGuideOpen] = useState(false);
  const [appInfoAppId, setAppInfoAppId] = useState<string | null>(null);
  const [uninstallAppId, setUninstallAppId] = useState<string | null>(null);
  const [activeSplitPanel, setActiveSplitPanel] = useState<ActiveSplitPanel | null>(null);
  const [controlPanelStartInEdit, setControlPanelStartInEdit] = useState(false);
  const [dockPage, setDockPage] = useState(0);
  const [activeHomePage, setActiveHomePage] = useState(0);
  const [edgeHoverSide, setEdgeHoverSide] = useState<'left' | 'right' | null>(null);
  const [launchedFromVault, setLaunchedFromVault] = useState(false);
  const [homePagerOffsetX, setHomePagerOffsetX] = useState(0);
  const [isHomeSwiping, setIsHomeSwiping] = useState(false);
  const [drawerDragY, setDrawerDragY] = useState(0);
  const [isDrawerDragging, setIsDrawerDragging] = useState(false);

  // Drag-and-drop visual state
  const [draggingAppId, setDraggingAppId] = useState<string | null>(null);
  const [dragOverTarget, setDragOverTarget] = useState<string | null>(null);

  // Lock gate state
  const [lockPrompt, setLockPrompt] = useState<{ reason: string; onSuccess: () => void } | null>(null);
  const [pinInput, setPinInput] = useState('');
  const [pinError, setPinError] = useState('');
  const [biometricBusy, setBiometricBusy] = useState(false);
  const [hiddenUnlocked, setHiddenUnlocked] = useState(false);

  const screenViewportRef = useRef<HTMLDivElement | null>(null);
  const drawerScrollRef = useRef<HTMLDivElement | null>(null);
  const searchInputRef = useRef<HTMLInputElement | null>(null);
  const longPressTimerRef = useRef<number | null>(null);
  const longPressTriggeredRef = useRef(false);
  const homeGestureStartRef = useRef<{ x: number; y: number; lastX: number; lastT: number; axis: 'x' | 'y' | null; blank: boolean; startedInTopZone: boolean } | null>(null);
  const drawerDragRef = useRef<{ startY: number; lastY: number; lastT: number; fromHeader: boolean; startedAtTop: boolean; active: boolean } | null>(null);
  const edgeHoverTimerRef = useRef<number | null>(null);
  const [wallpaperFailed, setWallpaperFailed] = useState(false);

  // Clamp active page when homePageCount changes
  useEffect(() => {
    if (activeHomePage >= state.homePageCount) {
      setActiveHomePage(Math.max(0, state.homePageCount - 1));
    }
  }, [activeHomePage, state.homePageCount]);

  // Re-lock Hidden Vault immediately when user exits the vault screen (if enabled)
  useEffect(() => {
    if (screen !== 'hidden' && !launchedFromVault && state.os.relockVaultOnExit && hiddenUnlocked) {
      setHiddenUnlocked(false);
    }
  }, [screen, launchedFromVault, state.os.relockVaultOnExit, hiddenUnlocked]);

  const clearEdgeHover = () => {
    if (edgeHoverTimerRef.current !== null) {
      window.clearTimeout(edgeHoverTimerRef.current);
      edgeHoverTimerRef.current = null;
    }
    setEdgeHoverSide(null);
  };

  const triggerEdgeSwitch = (side: 'left' | 'right') => {
    if (!draggingAppId || state.os.lockLayout) return;
    if (edgeHoverSide === side) return;
    clearEdgeHover();
    setEdgeHoverSide(side);
    edgeHoverTimerRef.current = window.setTimeout(() => {
      if (side === 'left') {
        if (activeHomePage > 0) {
          setActiveHomePage((p) => Math.max(0, p - 1));
        }
      } else {
        if (activeHomePage + 1 >= state.homePageCount) {
          onAddHomePage();
          setActiveHomePage(state.homePageCount);
        } else {
          setActiveHomePage((p) => p + 1);
        }
      }
      clearEdgeHover();
    }, 460);
  };

  useEffect(() => setWallpaperFailed(false), [wallpaper.src, state.os.customWallpaperSrc]);

  useEffect(() => {
    const timer = window.setInterval(() => setClockNow(new Date()), 30_000);
    return () => window.clearInterval(timer);
  }, []);

  useEffect(() => {
    if (screen === 'search' || (screen === 'drawer' && state.os.autoOpenKeyboardWithDrawer)) {
      const id = window.setTimeout(() => searchInputRef.current?.focus(), 60);
      return () => window.clearTimeout(id);
    }
  }, [screen, state.os.autoOpenKeyboardWithDrawer]);

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key !== 'Escape') return;
      if (homeMenuOpen) setHomeMenuOpen(false);
      else if (activeSplitPanel) setActiveSplitPanel(null);
      else if (wallpaperPickerOpen) setWallpaperPickerOpen(false);
      else if (widgetPickerOpen) setWidgetPickerOpen(false);
      else if (permissionsGuideOpen) setPermissionsGuideOpen(false);
      else if (appInfoAppId) setAppInfoAppId(null);
      else if (uninstallAppId) setUninstallAppId(null);
      else if (contextAppId) setContextAppId(null);
      else if (openFolderId) setOpenFolderId(null);
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [
    homeMenuOpen,
    activeSplitPanel,
    wallpaperPickerOpen,
    widgetPickerOpen,
    permissionsGuideOpen,
    appInfoAppId,
    uninstallAppId,
    contextAppId,
    openFolderId,
  ]);

  const cancelLongPress = () => {
    if (longPressTimerRef.current !== null) {
      window.clearTimeout(longPressTimerRef.current);
      longPressTimerRef.current = null;
    }
  };

  const startLongPress = (cb: () => void, ms = 420) => {
    cancelLongPress();
    longPressTriggeredRef.current = false;
    longPressTimerRef.current = window.setTimeout(() => {
      longPressTriggeredRef.current = true;
      cb();
    }, ms);
  };

  const isDark = state.theme === 'dark' || state.theme === 'amoled';
  const isLowEndMode = state.os.lowEndPerformanceMode;
  const allowGpuBlur = state.os.useRealtimeBlur && !isLowEndMode && !state.os.reducedMotion;
  const effectiveMaterialYou = state.materialYouEnabled && state.os.simulatedApiLevel >= 31;
  const accentColor = effectiveMaterialYou
    ? isDark
      ? wallpaper.palette.accentDark
      : wallpaper.palette.accentLight
    : isDark
    ? '#a1b4c4'
    : '#374151';
  const accentSoft = effectiveMaterialYou
    ? isDark
      ? wallpaper.palette.accentSoftDark
      : wallpaper.palette.accentSoftLight
    : isDark
    ? 'rgba(161,180,196,0.16)'
    : 'rgba(55,65,81,0.12)';
  const onAccent = effectiveMaterialYou
    ? isDark
      ? wallpaper.palette.onAccentDark
      : wallpaper.palette.onAccentLight
    : isDark
    ? '#111827'
    : '#ffffff';
  const surfaceBg =
    state.theme === 'amoled'
      ? '#000000'
      : isDark
      ? wallpaper.palette.surfaceDark
      : wallpaper.palette.surfaceLight;
  const dockBgBase = state.theme === 'amoled' ? '10, 10, 12' : isDark ? '24, 24, 28' : '250, 250, 248';
  const effectiveDockAlpha = allowGpuBlur
    ? state.os.dockOpacity / 100
    : Math.min(0.96, Math.max(0.78, state.os.dockOpacity / 100));
  const dockBg = `rgba(${dockBgBase}, ${effectiveDockAlpha.toFixed(2)})`;

  const homeLabelColorStyle =
    state.grid.labelColorMode === 'white'
      ? '#ffffff'
      : state.grid.labelColorMode === 'dark'
      ? '#18181b'
      : state.grid.labelColorMode === 'accent'
      ? accentColor
      : undefined;
  const homeLabelSizeClass =
    state.grid.labelSize === 'sm' ? 'text-[9px]' : state.grid.labelSize === 'lg' ? 'text-[12px]' : 'text-[11px]';
  const homeLabelShadowClass =
    state.grid.labelShadow && !isLowEndMode ? '[text-shadow:0_1px_2px_rgba(0,0,0,0.45)]' : '';
  const homeLabelClampClass = state.grid.labelSingleLine ? 'truncate' : 'line-clamp-2 text-center leading-tight';

  const parallaxOffset = !state.os.wallpaperParallax || isLowEndMode || state.os.reducedMotion
    ? 0
    : screen === 'feed'
    ? 14
    : screen === 'drawer' || screen === 'settings'
    ? -10
    : 0;

  const isBlankHomeTarget = (target: EventTarget | null) => {
    if (!(target instanceof HTMLElement)) return false;
    return !target.closest('button, input, textarea, select, a, [data-interactive="true"]');
  };

  const handleHomePointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (e.button === 2) return; // handled by onContextMenu
    if (draggingAppId) return; // pager locked only while icon is actively dragging
    const blank = isBlankHomeTarget(e.target);
    const viewportRect = screenViewportRef.current?.getBoundingClientRect() ?? e.currentTarget.getBoundingClientRect();
    const relY = (e.clientY - viewportRect.top) / Math.max(1, viewportRect.height);
    const startedInTopZone = relY >= 0 && relY <= state.os.topSwipeZonePercent / 100;
    const now = performance.now();
    homeGestureStartRef.current = {
      x: e.clientX,
      y: e.clientY,
      lastX: e.clientX,
      lastT: now,
      axis: null,
      blank,
      startedInTopZone,
    };
    if (blank) {
      startLongPress(() => {
        homeGestureStartRef.current = null;
        setHomePagerOffsetX(0);
        setIsHomeSwiping(false);
        setHomeMenuOpen(true);
      }, 430);
    }
  };

  const handleHomePointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    const start = homeGestureStartRef.current;
    if (!start || draggingAppId) return;
    const dx = e.clientX - start.x;
    const dy = e.clientY - start.y;

    // Arbitrate axis once past 10px touch slop
    if (start.axis === null && Math.hypot(dx, dy) > 10) {
      cancelLongPress();
      start.axis = Math.abs(dx) > Math.abs(dy) ? 'x' : 'y';
      if (start.axis === 'x') setIsHomeSwiping(true);
    }

    if (start.axis === 'x') {
      start.lastX = e.clientX;
      start.lastT = performance.now();
      // Slight rubber-band resistance at outer edges unless looping or left feed is available
      const atStartEdge = activeHomePage === 0 && dx > 0 && state.os.leftScreenMode === 'off' && !state.os.infinitePageLoop;
      const atEndEdge = activeHomePage >= state.homePageCount - 1 && dx < 0 && !state.os.infinitePageLoop;
      setHomePagerOffsetX(atStartEdge || atEndEdge ? dx * 0.28 : dx);
    }
  };

  const handleHomePointerUp = (e: React.PointerEvent<HTMLDivElement>) => {
    cancelLongPress();
    if (longPressTriggeredRef.current) {
      longPressTriggeredRef.current = false;
      homeGestureStartRef.current = null;
      setHomePagerOffsetX(0);
      setIsHomeSwiping(false);
      return;
    }
    const start = homeGestureStartRef.current;
    homeGestureStartRef.current = null;
    if (!start) return;

    const dx = e.clientX - start.x;
    const dy = e.clientY - start.y;
    const dt = Math.max(16, performance.now() - start.lastT);
    const vx = (e.clientX - start.lastX) / dt;

    if (start.axis === 'x') {
      if (dx < -55 || (dx < -24 && vx < -0.35)) {
        if (activeHomePage + 1 < state.homePageCount) {
          setActiveHomePage((p) => p + 1);
        } else if (state.os.infinitePageLoop && state.homePageCount > 1) {
          setActiveHomePage(0);
        }
      } else if (dx > 55 || (dx > 24 && vx > 0.35)) {
        if (activeHomePage > 0) {
          setActiveHomePage((p) => p - 1);
        } else if (state.os.leftScreenMode !== 'off') {
          onScreenChange('feed');
        } else if (state.os.infinitePageLoop && state.homePageCount > 1) {
          setActiveHomePage(state.homePageCount - 1);
        }
      }
      setHomePagerOffsetX(0);
      setIsHomeSwiping(false);
      return;
    }

    if (start.axis === 'y') {
      if (dy < -42 && state.os.swipeUpDrawerEnabled) {
        onScreenChange('drawer');
      } else if (
        dy > 48 &&
        Math.abs(dy) > Math.abs(dx) &&
        state.os.swipeDownNotifications &&
        start.blank &&
        start.startedInTopZone
      ) {
        if (state.os.fallbackToSystemShade) {
          onNotify('Fallback enabled: opens native Android notification shade');
          setActiveSplitPanel('notifications');
        } else {
          const viewportRect = screenViewportRef.current?.getBoundingClientRect() ?? e.currentTarget.getBoundingClientRect();
          const relX = (start.x - viewportRect.left) / Math.max(1, viewportRect.width);
          const ratio = state.os.splitPanelRatio / 100;
          setActiveSplitPanel(relX < ratio ? 'notifications' : 'controls');
        }
      }
    }
    setHomePagerOffsetX(0);
    setIsHomeSwiping(false);
  };

  const handleHomePointerCancel = () => {
    cancelLongPress();
    homeGestureStartRef.current = null;
    setHomePagerOffsetX(0);
    setIsHomeSwiping(false);
  };

  const handleDrawerPointerDown = (e: React.PointerEvent<HTMLDivElement>, fromHeader: boolean) => {
    const scrollTop = drawerScrollRef.current?.scrollTop ?? 0;
    drawerDragRef.current = {
      startY: e.clientY,
      lastY: e.clientY,
      lastT: performance.now(),
      fromHeader,
      startedAtTop: scrollTop <= 1,
      active: false,
    };
  };

  const handleDrawerPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    const meta = drawerDragRef.current;
    if (!meta) return;
    const dy = e.clientY - meta.startY;
    const atTopNow = (drawerScrollRef.current?.scrollTop ?? 0) <= 1;
    // Allow smooth pull-down to close from header OR when list is scrolled to very top
    if (dy > 8 && (meta.fromHeader || (meta.startedAtTop && atTopNow))) {
      meta.active = true;
      meta.lastY = e.clientY;
      meta.lastT = performance.now();
      setIsDrawerDragging(true);
      setDrawerDragY(Math.min(420, dy));
    } else if (meta.active && dy <= 0) {
      setDrawerDragY(0);
    }
  };

  const handleDrawerPointerEnd = (e: React.PointerEvent<HTMLDivElement>) => {
    const meta = drawerDragRef.current;
    drawerDragRef.current = null;
    if (!meta || !meta.active) {
      setDrawerDragY(0);
      setIsDrawerDragging(false);
      return;
    }
    const dy = e.clientY - meta.startY;
    const dt = Math.max(16, performance.now() - meta.lastT);
    const vy = (e.clientY - meta.lastY) / dt;
    const frameHeight = formFactor === 'landscape' ? 400 : 680;
    const threshold = frameHeight * 0.21;

    setIsDrawerDragging(false);
    if (dy > threshold || (dy > 44 && vy > 0.42)) {
      setDrawerDragY(0);
      onScreenChange('home');
    } else {
      // Smooth spring back open
      setDrawerDragY(0);
    }
  };

  const fontFamilyStyle =
    state.grid.fontFamily === 'plus-jakarta'
      ? 'var(--font-display)'
      : state.grid.fontFamily === 'jetbrains-mono'
      ? 'var(--font-mono)'
      : state.grid.fontFamily === 'system'
      ? 'system-ui, -apple-system, sans-serif'
      : 'var(--font-sans)';
  const fontScaleFactor =
    state.grid.fontScale === 'compact' ? 0.92 : state.grid.fontScale === 'large' ? 1.1 : 1;

  const getAppLabel = (app: AppEntry) => state.labelOverrides[app.id] || app.label;

  const getIconConfig = (appId: string) => {
    const override = state.os.perAppIconOverrides[appId];
    return {
      iconPackId: override?.iconPackId ?? state.os.iconPackId,
      shape: override?.shape ?? state.grid.iconShape,
    };
  };

  const getBadgeCount = (appId: string): number => {
    if (!state.os.notificationListenerEnabled) return 0;
    if (state.os.dismissedNotificationAppIds.includes(appId)) return 0;
    if (state.os.focusMode !== 'off' && !state.os.focusAllowedAppIds.includes(appId)) return 0;
    return SAMPLE_NOTIFICATIONS.find((n) => n.appId === appId)?.count ?? 0;
  };

  const installedApps = useMemo(
    () => APP_CATALOG.filter((a) => !state.uninstalledAppIds.includes(a.id)),
    [state.uninstalledAppIds]
  );

  const appById = useMemo(() => {
    const map = new Map<string, AppEntry>();
    for (const app of installedApps) map.set(app.id, app);
    return map;
  }, [installedApps]);

  const effectiveColumns = useMemo(() => {
    if (formFactor === 'tablet') return Math.max(state.grid.columns, 6);
    if (formFactor === 'foldable' || formFactor === 'landscape') return Math.max(state.grid.columns, 5);
    return state.grid.columns;
  }, [formFactor, state.grid.columns]);

  const drawerColumns = formFactor === 'phone' ? Math.max(4, Math.min(state.grid.columns, 5)) : effectiveColumns;

  const homeApps = useMemo(() => {
    const base = state.homeAppIds
      .map((id) => appById.get(id))
      .filter((a): a is AppEntry => Boolean(a))
      .filter((a) => !state.hiddenAppIds.includes(a.id));
    return state.os.focusMode === 'deep-work'
      ? base.filter((a) => state.os.focusAllowedAppIds.includes(a.id))
      : base;
  }, [state.homeAppIds, state.hiddenAppIds, state.os.focusMode, state.os.focusAllowedAppIds, appById]);

  const dockApps = useMemo(
    () =>
      state.dockAppIds
        .slice(0, state.grid.dockSize)
        .map((id) => appById.get(id))
        .filter((a): a is AppEntry => Boolean(a)),
    [state.dockAppIds, state.grid.dockSize, appById]
  );

  const standaloneWidgets = useMemo(
    () => state.widgets.filter((w) => !w.stackGroupId && w.kind !== 'glance-clock'),
    [state.widgets]
  );
  const stackedWidgets = useMemo(
    () => state.widgets.filter((w) => Boolean(w.stackGroupId)),
    [state.widgets]
  );
  const clockWidget = useMemo(
    () => state.widgets.find((w) => w.kind === 'glance-clock') ?? null,
    [state.widgets]
  );

  const visibleDrawerApps = useMemo(() => {
    const list = installedApps.filter((app) => {
      if (state.hiddenAppIds.includes(app.id)) return false;
      if (state.hideBloatware && state.bloatwareAppIds.includes(app.id)) return false;
      return true;
    });
    return [...list].sort((a, b) => {
      if (state.drawerSort === 'usage' && state.os.usageAccessGranted) {
        const diff = (state.usageCounts[b.id] ?? 0) - (state.usageCounts[a.id] ?? 0);
        return diff !== 0 ? diff : getAppLabel(a).localeCompare(getAppLabel(b));
      }
      if (state.drawerSort === 'recent' && state.os.usageAccessGranted) {
        const diff = (state.lastUsedTimestamps[b.id] ?? 0) - (state.lastUsedTimestamps[a.id] ?? 0);
        return diff !== 0 ? diff : getAppLabel(a).localeCompare(getAppLabel(b));
      }
      return getAppLabel(a).localeCompare(getAppLabel(b));
    });
  }, [installedApps, state.hiddenAppIds, state.hideBloatware, state.bloatwareAppIds, state.drawerSort, state.os.usageAccessGranted, state.usageCounts, state.lastUsedTimestamps, state.labelOverrides]);

  const hiddenApps = useMemo(
    () => installedApps.filter((a) => state.hiddenAppIds.includes(a.id)),
    [installedApps, state.hiddenAppIds]
  );

  const bloatwareApps = useMemo(
    () => installedApps.filter((a) => state.bloatwareAppIds.includes(a.id)),
    [installedApps, state.bloatwareAppIds]
  );

  const categorizedDrawer = useMemo(() => {
    const groups = new Map<AppCategory, AppEntry[]>();
    for (const app of visibleDrawerApps) {
      const bucket = groups.get(app.category) ?? [];
      bucket.push(app);
      groups.set(app.category, bucket);
    }
    return Array.from(groups.entries()).sort((a, b) => a[0].localeCompare(b[0]));
  }, [visibleDrawerApps]);

  const availableLetters = useMemo(() => {
    const set = new Set<string>();
    for (const app of visibleDrawerApps) set.add(getAppLabel(app).charAt(0).toUpperCase());
    return set;
  }, [visibleDrawerApps, state.labelOverrides]);

  const smartSuggestions = useMemo(
    () => [...visibleDrawerApps].sort((a, b) => (state.usageCounts[b.id] ?? 0) - (state.usageCounts[a.id] ?? 0)).slice(0, 6),
    [visibleDrawerApps, state.usageCounts]
  );

  const calcResult = useMemo(() => evaluateMathExpression(searchQuery), [searchQuery]);
  const unitResult = useMemo(() => evaluateUnitConversion(searchQuery), [searchQuery]);

  const searchResults = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) {
      return {
        apps: visibleDrawerApps.slice(0, 8),
        shortcuts: SETTINGS_SHORTCUTS.slice(0, 4),
        files: LOCAL_FILES.slice(0, 3),
        contacts: state.contactsPermissionGranted ? DEMO_CONTACTS.slice(0, 3) : [],
      };
    }
    return {
      apps: installedApps.filter((a) => {
        if (state.hiddenAppIds.includes(a.id)) return false;
        return (
          getAppLabel(a).toLowerCase().includes(q) ||
          a.category.toLowerCase().includes(q) ||
          a.packageName.toLowerCase().includes(q)
        );
      }),
      shortcuts: SETTINGS_SHORTCUTS.filter(
        (s) => s.title.toLowerCase().includes(q) || s.subtitle.toLowerCase().includes(q) || s.intentAction.toLowerCase().includes(q)
      ),
      files: LOCAL_FILES.filter((f) => f.name.toLowerCase().includes(q) || f.path.toLowerCase().includes(q)),
      contacts: state.contactsPermissionGranted
        ? DEMO_CONTACTS.filter((c) => c.name.toLowerCase().includes(q) || c.phone.includes(q) || c.group.toLowerCase().includes(q))
        : [],
    };
  }, [searchQuery, visibleDrawerApps, installedApps, state.hiddenAppIds, state.contactsPermissionGranted, state.labelOverrides]);

  const requestAppOpen = (app: AppEntry) => {
    if (longPressTriggeredRef.current) {
      longPressTriggeredRef.current = false;
      return;
    }
    const executeOpen = () => {
      onLaunchApp(app.id);
      setLaunchedShortcut(null);
      setLaunchedApp(app);
      setContextAppId(null);
      setOpenFolderId(null);
    };
    if (state.lockedAppIds.includes(app.id) && state.pinLock.enabled) {
      setPinInput('');
      setPinError('');
      setLockPrompt({ reason: `Unlock ${getAppLabel(app)}`, onSuccess: executeOpen });
      return;
    }
    executeOpen();
  };

  const openContextMenu = (app: AppEntry, source: 'home' | 'dock' | 'drawer') => {
    setContextAppId(app.id);
    setContextSource(source);
    setRenameDraft(state.labelOverrides[app.id] || '');
  };

  const requestHiddenDrawer = () => {
    if (state.pinLock.enabled && state.pinLock.lockHiddenDrawer && !hiddenUnlocked) {
      setPinInput('');
      setPinError('');
      setLockPrompt({
        reason: 'Unlock Hidden Drawer',
        onSuccess: () => {
          setHiddenUnlocked(true);
          onScreenChange('hidden');
        },
      });
      return;
    }
    onScreenChange('hidden');
  };

  const verifyPinValue = async (candidate: string) => {
    if (!lockPrompt) return;
    const valid = await verifyPin(candidate, state.pinLock.saltHex, state.pinLock.hashHex);
    if (valid) {
      const action = lockPrompt.onSuccess;
      setLockPrompt(null);
      setPinInput('');
      setPinError('');
      action();
    } else {
      setPinError('Incorrect PIN. Try again.');
      setPinInput('');
    }
  };

  const handlePinDigit = (digit: string) => {
    if (pinInput.length >= 4) return;
    const next = `${pinInput}${digit}`;
    setPinError('');
    setPinInput(next);
    if (next.length === 4) {
      void verifyPinValue(next);
    }
  };

  const handlePinBackspace = () => {
    setPinError('');
    setPinInput((prev) => prev.slice(0, -1));
  };

  const handleBiometricVerify = () => {
    if (!lockPrompt) return;
    setBiometricBusy(true);
    setPinError('');
    window.setTimeout(() => {
      setBiometricBusy(false);
      const action = lockPrompt.onSuccess;
      setLockPrompt(null);
      setPinInput('');
      onNotify('Verified via BiometricPrompt simulation');
      action();
    }, 360);
  };

  const scrollToLetter = (letter: string) => {
    setActiveLetter(letter);
    if (state.drawerSort !== 'alpha') onChangeSort('alpha');
    if (state.groupByCategory) onToggleCategoryGrouping();
    window.setTimeout(() => {
      drawerScrollRef.current?.querySelector(`[data-letter="${letter}"]`)?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }, 30);
    window.setTimeout(() => setActiveLetter(null), 700);
  };

  const openFolder: CustomFolder | null = state.folders.find((f) => f.id === openFolderId) ?? null;
  const contextApp = contextAppId ? appById.get(contextAppId) ?? null : null;
  const appInfoApp = appInfoAppId ? appById.get(appInfoAppId) ?? null : null;
  const uninstallApp = uninstallAppId ? appById.get(uninstallAppId) ?? null : null;

  const timeString = clockNow.toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit', hour12: true });
  const dateString = clockNow.toLocaleDateString('en-US', { weekday: 'short', month: 'short', day: 'numeric' });
  const frame = FRAME_DIMENSIONS[formFactor];

  const wallpaperDisplaySrc = state.os.customWallpaperSrc ?? (wallpaper.src && !wallpaperFailed ? wallpaper.src : null);

  const homeTextClass =
    state.theme === 'amoled' || wallpaper.isDarkWallpaper || state.os.textOnlyMode
      ? 'text-zinc-50 drop-shadow-[0_1px_2px_rgba(0,0,0,0.65)]'
      : 'text-zinc-900 drop-shadow-[0_1px_2px_rgba(255,255,255,0.6)]';

  const statusIconToneClass = state.os.forceDarkStatusIcons
    ? 'text-zinc-900'
    : screen === 'home'
    ? homeTextClass
    : isDark
    ? 'text-zinc-200'
    : 'text-zinc-800';

  const scrimOverlay =
    state.theme === 'amoled' || state.os.textOnlyMode
      ? 'bg-black'
      : wallpaper.isDarkWallpaper || state.os.customWallpaperSrc
      ? 'bg-gradient-to-b from-black/35 via-black/15 to-black/55'
      : state.theme === 'dark'
      ? 'bg-gradient-to-b from-black/55 via-black/40 to-black/65'
      : 'bg-gradient-to-b from-white/25 via-transparent to-black/25';

  const isDrawerWide = formFactor === 'tablet' || formFactor === 'foldable' || formFactor === 'landscape';
  const currentTrack = OFFLINE_MEDIA_TRACKS[state.os.mediaTrackIndex % OFFLINE_MEDIA_TRACKS.length];
  const activeStackedWidget = stackedWidgets.length > 0 ? stackedWidgets[activeStackIndex % stackedWidgets.length] : null;

  const formatLastUsed = (ts?: number) => {
    if (!ts) return 'Never';
    const diffMin = Math.max(0, Math.round((Date.now() - ts) / 60_000));
    if (diffMin < 1) return 'Just now';
    if (diffMin < 60) return `${diffMin}m ago`;
    const hours = Math.round(diffMin / 60);
    return hours < 24 ? `${hours}h ago` : `${Math.round(hours / 24)}d ago`;
  };

  const renderWidgetBody = (widget: WidgetInstance) => {
    if (widget.kind === 'glance-calendar') {
      return (
        <div className="flex items-start gap-2.5">
          <CalendarDays className="mt-0.5 h-4 w-4 shrink-0" style={{ color: accentColor }} aria-hidden="true" />
          <div className="min-w-0">
            <div className={`truncate text-xs font-semibold ${isDark ? 'text-zinc-100' : 'text-zinc-900'}`}>
              Design Review · 14:30
            </div>
            <div className={`truncate text-[10px] ${isDark ? 'text-zinc-400' : 'text-zinc-600'}`}>
              Room B · Local calendar
            </div>
          </div>
        </div>
      );
    }
    if (widget.kind === 'glance-media') {
      return (
        <div className="flex items-center justify-between gap-2">
          <div className="min-w-0">
            <div className={`truncate text-xs font-semibold ${isDark ? 'text-zinc-100' : 'text-zinc-900'}`}>
              {currentTrack.title}
            </div>
            <div className={`truncate text-[10px] ${isDark ? 'text-zinc-400' : 'text-zinc-600'}`}>
              {currentTrack.artist} · {currentTrack.duration}
            </div>
          </div>
          <div className="flex shrink-0 items-center gap-1">
            <button
              type="button"
              aria-label="Previous track"
              onClick={() => onUpdateOs({ mediaTrackIndex: (state.os.mediaTrackIndex - 1 + OFFLINE_MEDIA_TRACKS.length) % OFFLINE_MEDIA_TRACKS.length })}
              className="flex h-6 w-6 items-center justify-center rounded-md hover:bg-black/15"
            >
              <SkipBack className="h-3 w-3" aria-hidden="true" />
            </button>
            <button
              type="button"
              aria-label={state.os.mediaPlaying ? 'Pause' : 'Play'}
              onClick={() => onUpdateOs({ mediaPlaying: !state.os.mediaPlaying })}
              className="flex h-7 w-7 items-center justify-center rounded-full"
              style={{ backgroundColor: accentColor, color: onAccent }}
            >
              {state.os.mediaPlaying ? <Pause className="h-3 w-3" aria-hidden="true" /> : <Play className="h-3 w-3" aria-hidden="true" />}
            </button>
            <button
              type="button"
              aria-label="Next track"
              onClick={() => onUpdateOs({ mediaTrackIndex: (state.os.mediaTrackIndex + 1) % OFFLINE_MEDIA_TRACKS.length })}
              className="flex h-6 w-6 items-center justify-center rounded-md hover:bg-black/15"
            >
              <SkipForward className="h-3 w-3" aria-hidden="true" />
            </button>
          </div>
        </div>
      );
    }
    return (
      <div>
        <div className="flex items-center justify-between gap-2">
          <span className={`truncate text-xs font-semibold ${isDark ? 'text-zinc-100' : 'text-zinc-900'}`}>{widget.title}</span>
          <span className="font-mono text-[9px] text-zinc-400">3P</span>
        </div>
        <p className={`mt-1 line-clamp-2 text-[10px] leading-relaxed ${isDark ? 'text-zinc-400' : 'text-zinc-600'}`}>
          {widget.title === 'Note Scratchpad' ? '• Verify R8 keep rules\n• Export v2 backup JSON' : '2 priorities remaining today'}
        </p>
      </div>
    );
  };

  return (
    <div className="flex w-full flex-col items-center gap-3">
      <div className={`relative mx-auto overflow-hidden rounded-[34px] border border-zinc-300/80 bg-zinc-950 p-[8px] shadow-[0_24px_60px_-20px_rgba(0,0,0,0.45)] transition-all duration-200 dark:border-zinc-700/80 ${frame.outer}`}>
        <div
          ref={screenViewportRef}
          className={`relative flex w-full flex-col overflow-hidden rounded-[26px] ${frame.aspect} ${
            isLowEndMode
              ? '[&_*]:!backdrop-blur-none [&_*]:!shadow-none [&_*]:!animate-none [&_*]:!transition-none'
              : !allowGpuBlur
              ? `[&_*]:!backdrop-blur-none ${
                  state.os.reducedMotion || state.os.animationSpeed === 'off'
                    ? '[&_*]:!animate-none [&_*]:!transition-none'
                    : state.os.animationSpeed === 'fast'
                    ? '[&_*]:!duration-100'
                    : ''
                }`
              : state.os.animationSpeed === 'fast'
              ? '[&_*]:!duration-100'
              : ''
          }`}
          style={{ backgroundColor: surfaceBg, fontFamily: fontFamilyStyle, fontSize: `${fontScaleFactor * 100}%` }}
        >
          {/* Wallpaper Layer with Parallax */}
          {wallpaperDisplaySrc && state.theme !== 'amoled' && !state.os.textOnlyMode ? (
            <img
              src={wallpaperDisplaySrc}
              alt="Home wallpaper"
              referrerPolicy="no-referrer"
              onError={() => setWallpaperFailed(true)}
              className="pointer-events-none absolute inset-0 h-full w-full object-cover transition-transform duration-300"
              style={{
                transform: `scale(${state.os.wallpaperParallax && !isLowEndMode && !state.os.reducedMotion ? 1.08 : 1}) translateX(${parallaxOffset}px)`,
              }}
            />
          ) : (
            <div
              className="pointer-events-none absolute inset-0"
              style={{
                background:
                  state.theme === 'amoled' || state.os.textOnlyMode
                    ? '#000000'
                    : `linear-gradient(160deg, ${wallpaper.palette.surfaceDark}, ${wallpaper.palette.accentStrongDark})`,
              }}
            />
          )}

          <div className={`pointer-events-none absolute inset-0 ${scrimOverlay}`} />

          {/* Status Bar — split top-edge swipe zone: left = Notifications, right = Control Panel */}
          {state.os.showStatusBar && (
            <div
              onPointerDown={(e) => {
                if (screen !== 'home' || draggingAppId) return;
                const rect = e.currentTarget.getBoundingClientRect();
                const relX = (e.clientX - rect.left) / Math.max(1, rect.width);
                const startX = e.clientX;
                const startY = e.clientY;
                const ratio = state.os.splitPanelRatio / 100;
                const onUp = (ev: PointerEvent) => {
                  window.removeEventListener('pointerup', onUp);
                  const dy = ev.clientY - startY;
                  const dx = ev.clientX - startX;
                  if (dy > 16 && Math.abs(dy) > Math.abs(dx) && state.os.swipeDownNotifications) {
                    if (state.os.fallbackToSystemShade) {
                      onNotify('Fallback enabled: opens native Android notification shade');
                      setActiveSplitPanel('notifications');
                    } else {
                      setActiveSplitPanel(relX < ratio ? 'notifications' : 'controls');
                    }
                  }
                };
                window.addEventListener('pointerup', onUp, { once: true });
              }}
              title={`Top ${state.os.topSwipeZonePercent}% split zone (${state.os.splitPanelRatio}% left: Notifications / right: Control Panel)`}
              className={`relative z-20 flex h-8 shrink-0 items-center justify-between px-5 text-[11px] font-medium tabular-nums select-none ${statusIconToneClass}`}
            >
              <span>{timeString.replace(/\s?(AM|PM)/i, '')}</span>
              <span className="h-2.5 w-2.5 rounded-full bg-black/75 ring-1 ring-white/10" aria-hidden="true" />
              <div className="flex items-center gap-1.5">
                <Signal className="h-3 w-3" aria-hidden="true" />
                <Wifi className="h-3 w-3" aria-hidden="true" />
                <BatteryFull className="h-3.5 w-3.5" aria-hidden="true" />
              </div>
            </div>
          )}

          {/* SETTINGS SCREEN */}
          {screen === 'settings' && (
            <LauncherSettingsScreen
              state={state}
              isDark={isDark}
              accentColor={accentColor}
              onAccent={onAccent}
              onBackHome={() => onScreenChange('home')}
              onUpdateGrid={onUpdateGrid}
              onUpdateOs={onUpdateOs}
              onThemeChange={onThemeChange}
              onToggleMaterialYou={onToggleMaterialYou}
              onChangeSort={onChangeSort}
              onToggleCategoryGrouping={onToggleCategoryGrouping}
              onToggleHideBloatware={onToggleHideBloatware}
              onOpenHiddenDrawer={requestHiddenDrawer}
              onOpenDefaultChooser={onOpenDefaultChooser}
              onRequestAccessibilityEnable={onOpenAccessibilityDisclosure}
              onToggleContactsPermission={onToggleContactsPermission}
              onOpenPermissionsGuide={() => setPermissionsGuideOpen(true)}
              onExportJson={onExportJson}
              onImportJsonText={onImportJsonText}
              onRestoreUninstalled={onRestoreUninstalled}
              onClearIconCache={() => onNotify('Icon cache cleared (local drawables rebuilt)')}
              onOpenSystemLockSettings={() =>
                onNotify('Opens Android native Settings.ACTION_SECURITY_SETTINGS (no Keyguard override)')
              }
              onOpenWallpaperPicker={() => {
                onScreenChange('home');
                setWallpaperPickerOpen(true);
              }}
              onEditControlPanel={() => {
                onScreenChange('home');
                setControlPanelStartInEdit(true);
                setActiveSplitPanel('controls');
              }}
              onRestartLauncher={() => {
                onScreenChange('home');
                setHomeMenuOpen(false);
                setActiveSplitPanel(null);
                setControlPanelStartInEdit(false);
                onNotify('GridLaunch restarted cleanly');
              }}
            />
          )}

          {/* LEFT SCREEN: RSS FEED / SMART SUGGESTIONS */}
          {screen === 'feed' && (
            <div
              className="animate-sheet-in relative z-20 flex min-h-0 flex-1 flex-col backdrop-blur-xl"
              style={{ backgroundColor: state.theme === 'amoled' ? '#000000' : isDark ? 'rgba(16,17,20,0.96)' : 'rgba(247,246,243,0.97)' }}
            >
              <div className="flex shrink-0 items-center justify-between border-b border-zinc-200/80 px-4 pb-3 pt-2 dark:border-zinc-800/80">
                <div>
                  <h3 className={`font-display text-sm font-semibold ${isDark ? 'text-zinc-100' : 'text-zinc-900'}`}>
                    {state.os.leftScreenMode === 'suggestions' ? 'Smart suggestions' : 'Offline RSS feed'}
                  </h3>
                  <p className="text-[10px] text-zinc-500">
                    {state.os.focusMode !== 'off' ? `Focus active · ${state.os.focusMode}` : 'Left screen panel'}
                  </p>
                </div>
                <button type="button" onClick={() => onScreenChange('home')} aria-label="Back to home" className="flex h-8 w-8 items-center justify-center rounded-lg">
                  <ChevronRight className="h-4 w-4" aria-hidden="true" />
                </button>
              </div>

              <div className="thin-scroll flex-1 space-y-4 overflow-y-auto px-4 pb-6 pt-3">
                {state.os.notificationListenerEnabled && (
                  <section>
                    <div className="mb-2 flex items-center justify-between text-[11px] font-medium text-zinc-500">
                      <span>Recent notifications</span>
                      <span>{state.os.otpRedactionEnabled ? 'OTP protected' : 'Full preview'}</span>
                    </div>
                    <div className={`divide-y rounded-xl border ${isDark ? 'divide-zinc-800 border-zinc-800 bg-zinc-900/50' : 'divide-zinc-200 border-zinc-200 bg-white'}`}>
                      {SAMPLE_NOTIFICATIONS.filter((n) => !state.os.dismissedNotificationAppIds.includes(n.appId)).map((n) => {
                        const app = appById.get(n.appId);
                        const redacted = n.isSensitiveOtp && state.os.otpRedactionEnabled;
                        const sentReply = state.os.sentInlineReplies[n.appId];
                        return (
                          <div key={n.appId} className="px-3 py-2.5">
                            <div className="flex items-center justify-between gap-2 text-[11px]">
                              <span className={`font-medium ${isDark ? 'text-zinc-100' : 'text-zinc-900'}`}>
                                {app ? getAppLabel(app) : n.appId} · {n.count}
                              </span>
                              <div className="flex items-center gap-2">
                                <span className="text-[10px] text-zinc-500">{n.receivedAtLabel}</span>
                                <button
                                  type="button"
                                  onClick={() => onUpdateOs({ dismissedNotificationAppIds: [...state.os.dismissedNotificationAppIds, n.appId] })}
                                  className="text-[10px] underline text-zinc-400"
                                >
                                  Clear
                                </button>
                              </div>
                            </div>
                            <p className={`mt-0.5 text-[11px] ${redacted ? 'italic text-zinc-500' : isDark ? 'text-zinc-400' : 'text-zinc-600'}`}>
                              {redacted ? 'Sensitive verification code hidden (Android 15+ protection).' : n.previewText}
                            </p>
                            {sentReply && <div className="mt-1 text-[10px] text-emerald-500">Replied inline: “{sentReply}”</div>}
                            {!redacted && (n.appId === 'messages' || n.appId === 'mail') && (
                              <form
                                onSubmit={(e) => {
                                  e.preventDefault();
                                  const draft = (replyDrafts[n.appId] || '').trim();
                                  if (!draft) return;
                                  onUpdateOs({ sentInlineReplies: { ...state.os.sentInlineReplies, [n.appId]: draft } });
                                  setReplyDrafts((prev) => ({ ...prev, [n.appId]: '' }));
                                  onNotify('Sent inline reply');
                                }}
                                className="mt-2 flex items-center gap-1.5"
                              >
                                <input
                                  type="text"
                                  value={replyDrafts[n.appId] || ''}
                                  onChange={(e) => setReplyDrafts((prev) => ({ ...prev, [n.appId]: e.target.value }))}
                                  placeholder="Inline reply…"
                                  className={`h-7 flex-1 rounded-lg border px-2 text-[11px] ${isDark ? 'border-zinc-700 bg-zinc-950 text-zinc-100' : 'border-zinc-300 bg-zinc-50 text-zinc-900'}`}
                                />
                                <button type="submit" aria-label="Send reply" className="flex h-7 w-7 items-center justify-center rounded-lg" style={{ backgroundColor: accentColor, color: onAccent }}>
                                  <Send className="h-3 w-3" aria-hidden="true" />
                                </button>
                              </form>
                            )}
                          </div>
                        );
                      })}
                    </div>
                  </section>
                )}

                {state.os.leftScreenMode === 'off' ? (
                  <div className="rounded-xl border border-dashed border-zinc-600/50 p-5 text-center text-xs text-zinc-500">Left-screen panel is off.</div>
                ) : state.os.leftScreenMode === 'suggestions' ? (
                  <div className="grid grid-cols-3 gap-2.5">
                    {smartSuggestions.map((app) => {
                      const cfg = getIconConfig(app.id);
                      return (
                        <button
                          key={app.id}
                          type="button"
                          onClick={() => requestAppOpen(app)}
                          className={`flex flex-col items-center gap-1.5 rounded-xl border p-2.5 ${isDark ? 'border-zinc-800 bg-zinc-900/60' : 'border-zinc-200 bg-white'}`}
                        >
                          <AppIconBadge app={app} theme={state.theme} shape={cfg.shape} iconPackId={cfg.iconPackId} size="sm" materialYouAccent={accentColor} materialYouEnabled={state.materialYouEnabled} badgeCount={getBadgeCount(app.id)} />
                          <span className="max-w-[68px] truncate text-[11px] font-medium">{getAppLabel(app)}</span>
                        </button>
                      );
                    })}
                  </div>
                ) : (
                  <div className="space-y-2.5">
                    {OFFLINE_RSS_FEED.map((item) => (
                      <article key={item.id} className={`rounded-xl border p-3.5 ${isDark ? 'border-zinc-800 bg-zinc-900/60' : 'border-zinc-200 bg-white'}`}>
                        <div className="flex items-center gap-1.5 text-[10px] text-zinc-500">
                          <Rss className="h-3 w-3 shrink-0" style={{ color: accentColor }} aria-hidden="true" />
                          <span>{item.source}</span>
                          <span>·</span>
                          <span>{item.publishedLabel}</span>
                        </div>
                        <h4 className={`mt-1 text-xs font-semibold ${isDark ? 'text-zinc-100' : 'text-zinc-900'}`}>{item.title}</h4>
                        <p className={`mt-1 text-[11px] leading-relaxed ${isDark ? 'text-zinc-400' : 'text-zinc-600'}`}>{item.summary}</p>
                      </article>
                    ))}
                  </div>
                )}
              </div>
            </div>
          )}

          {/* HOME SCREEN — Dedicated blank-space long-press (HiOS scale-down + bottom bar), Swipe-Up Drawer, Swipe-Down Shade, Double-Tap Lock, and Drag-and-Drop */}
          {screen === 'home' && (
            <div
              onDoubleClick={(e) => {
                if (!isBlankHomeTarget(e.target)) return;
                if (state.os.accessibilityLockEnabled) {
                  onSetScreenLockedOverlay(true);
                  onNotify('Locked via AccessibilityService');
                } else {
                  onOpenAccessibilityDisclosure();
                }
              }}
              onContextMenu={(e) => {
                if (!isBlankHomeTarget(e.target)) return;
                e.preventDefault();
                cancelLongPress();
                setHomeMenuOpen(true);
              }}
              onPointerDown={handleHomePointerDown}
              onPointerMove={handleHomePointerMove}
              onPointerUp={handleHomePointerUp}
              onPointerCancel={handleHomePointerCancel}
              onWheel={(e) => {
                if (e.ctrlKey && state.os.pinchOverviewEnabled) {
                  e.preventDefault();
                  setHomeMenuOpen(true);
                }
              }}
              className={`relative z-10 flex min-h-0 flex-1 flex-col justify-between px-4 pb-3 pt-2 select-none transition-all duration-200 ease-out origin-top ${
                homeMenuOpen
                  ? 'scale-[0.90] -translate-y-1 rounded-[24px] ring-1 ring-white/25 shadow-2xl'
                  : 'scale-100'
              }`}
              style={
                homeMenuOpen
                  ? { backgroundColor: isDark ? 'rgba(0,0,0,0.22)' : 'rgba(255,255,255,0.16)' }
                  : undefined
              }
            >
              {/* Top Clock & Optional Weather */}
              <div className={`flex items-start justify-between gap-3 px-1 ${homeTextClass}`}>
                <div onClick={(e) => e.stopPropagation()}>
                  {clockWidget && (
                    <>
                      <div className="font-display text-3xl font-semibold leading-none tracking-tight tabular-nums">
                        {timeString.replace(/\s?(AM|PM)/i, '')}
                      </div>
                      <div className="mt-1 flex items-center gap-2 text-xs opacity-85">
                        <span>{dateString}</span>
                        {state.os.weatherCity.trim() && (
                          <>
                            <span>·</span>
                            <span className="inline-flex items-center gap-1">
                              <CloudSun className="h-3.5 w-3.5" aria-hidden="true" />
                              <span>18° {state.os.weatherCity.trim()}</span>
                            </span>
                          </>
                        )}
                      </div>
                    </>
                  )}
                </div>

                {!state.isDefaultLauncher && (
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      onOpenDefaultChooser();
                    }}
                    className="shrink-0 whitespace-nowrap rounded-xl px-2.5 py-1.5 text-[11px] font-medium backdrop-blur-md"
                    style={{ backgroundColor: dockBg, color: isDark ? '#f4f4f5' : '#18181b', border: isDark ? '1px solid rgba(255,255,255,0.12)' : '1px solid rgba(0,0,0,0.08)' }}
                  >
                    Set default
                  </button>
                )}
              </div>

              {state.os.textOnlyMode ? (
                <div className="my-auto space-y-2 py-4">
                  {[...dockApps, ...homeApps].slice(0, 8).map((app) => (
                    <button key={app.id} type="button" onClick={() => requestAppOpen(app)} className="flex w-full items-baseline justify-between rounded-lg px-2 py-1 text-left">
                      <span className="font-display text-2xl font-medium text-zinc-100">{getAppLabel(app)}</span>
                      {getBadgeCount(app.id) > 0 && <span className="font-mono text-xs text-zinc-400">{getBadgeCount(app.id)}</span>}
                    </button>
                  ))}
                </div>
              ) : (
                <div className="my-auto min-h-0 space-y-3 overflow-y-auto py-2 no-scrollbar">
                  {/* Stacked Widget Layer */}
                  {activeStackedWidget && (
                    <div
                      data-interactive="true"
                      onDoubleClick={(e) => e.stopPropagation()}
                      className="rounded-2xl border p-3 backdrop-blur-md"
                      style={{ backgroundColor: dockBg, borderColor: isDark ? 'rgba(255,255,255,0.14)' : 'rgba(24,24,27,0.10)', color: isDark ? '#f4f4f5' : '#18181b' }}
                    >
                      {renderWidgetBody(activeStackedWidget)}
                      {stackedWidgets.length > 1 && (
                        <button
                          type="button"
                          onClick={() => setActiveStackIndex((i) => i + 1)}
                          className="mt-2 flex w-full items-center justify-between border-t border-white/10 pt-1.5 text-[10px] opacity-75 hover:opacity-100"
                        >
                          <span className="inline-flex items-center gap-1">
                            <Layers className="h-3 w-3" aria-hidden="true" />
                            <span>Layer {(activeStackIndex % stackedWidgets.length) + 1}/{stackedWidgets.length}</span>
                          </span>
                          <span>Tap to flip stack</span>
                        </button>
                      )}
                    </div>
                  )}

                  {/* Standalone Resizable Widgets */}
                  {standaloneWidgets.length > 0 && (
                    <div className="grid grid-cols-4 gap-2" onDoubleClick={(e) => e.stopPropagation()}>
                      {standaloneWidgets.slice(0, 2).map((w) => (
                        <div
                          key={w.id}
                          className="rounded-2xl border p-2.5 backdrop-blur-md"
                          style={{
                            gridColumn: `span ${Math.min(4, Math.max(2, w.colSpan))} / span ${Math.min(4, Math.max(2, w.colSpan))}`,
                            minHeight: w.rowSpan >= 2 ? 90 : undefined,
                            backgroundColor: dockBg,
                            borderColor: isDark ? 'rgba(255,255,255,0.14)' : 'rgba(24,24,27,0.10)',
                            color: isDark ? '#f4f4f5' : '#18181b',
                          }}
                        >
                          {renderWidgetBody(w)}
                        </div>
                      ))}
                    </div>
                  )}

                  {/* Multi-page Home Grid with empty-cell drops & left/right edge drag page switching */}
                  <div className="relative">
                    {draggingAppId && !state.os.lockLayout && (
                      <>
                        {activeHomePage > 0 && (
                          <div
                            onDragOver={(e) => {
                              e.preventDefault();
                              triggerEdgeSwitch('left');
                            }}
                            onDragLeave={clearEdgeHover}
                            onDrop={(e) => {
                              e.preventDefault();
                              clearEdgeHover();
                              const src = e.dataTransfer.getData('text/plain') || draggingAppId;
                              if (src) {
                                const targetPg = Math.max(0, activeHomePage - 1);
                                onMoveAppToPage(src, targetPg, 0, 0);
                                setActiveHomePage(targetPg);
                              }
                              setDraggingAppId(null);
                              setDragOverTarget(null);
                            }}
                            className={`absolute -left-2 bottom-0 top-0 z-20 flex w-9 items-center justify-center rounded-r-2xl border border-dashed text-[9px] font-semibold transition-colors ${
                              edgeHoverSide === 'left'
                                ? 'border-white/90 bg-white/25 text-white'
                                : 'border-white/40 bg-black/25 text-white/75'
                            }`}
                          >
                            ‹
                          </div>
                        )}
                        <div
                          onDragOver={(e) => {
                            e.preventDefault();
                            triggerEdgeSwitch('right');
                          }}
                          onDragLeave={clearEdgeHover}
                          onDrop={(e) => {
                            e.preventDefault();
                            clearEdgeHover();
                            const src = e.dataTransfer.getData('text/plain') || draggingAppId;
                            if (src) {
                              const targetPg = activeHomePage + 1;
                              onMoveAppToPage(src, targetPg, 0, 0);
                              setActiveHomePage(Math.min(7, targetPg));
                            }
                            setDraggingAppId(null);
                            setDragOverTarget(null);
                          }}
                          className={`absolute -right-2 bottom-0 top-0 z-20 flex w-9 items-center justify-center rounded-l-2xl border border-dashed text-[9px] font-semibold transition-colors ${
                            edgeHoverSide === 'right'
                              ? 'border-white/90 bg-white/25 text-white'
                              : 'border-white/40 bg-black/25 text-white/75'
                          }`}
                          title={activeHomePage + 1 >= state.homePageCount ? 'Drop to create new page' : 'Drop for next page'}
                        >
                          {activeHomePage + 1 >= state.homePageCount ? '+' : '›'}
                        </div>
                      </>
                    )}

                    {/* Folders shown on page 0 */}
                    {activeHomePage === 0 && state.folders.length > 0 && (
                      <div
                        className="mb-2 grid"
                        style={{
                          gridTemplateColumns: `repeat(${effectiveColumns}, minmax(0, 1fr))`,
                          columnGap: `${Math.max(4, state.grid.iconPadding - 2)}px`,
                        }}
                      >
                        {state.folders.slice(0, 2).map((folder) => {
                          const miniApps = folder.appIds.map((id) => appById.get(id)).filter((a): a is AppEntry => Boolean(a)).slice(0, 4);
                          const isTarget = dragOverTarget === `folder:${folder.id}`;
                          return (
                            <button
                              key={folder.id}
                              type="button"
                              onDragOver={(e) => {
                                e.preventDefault();
                                setDragOverTarget(`folder:${folder.id}`);
                              }}
                              onDragLeave={() => setDragOverTarget(null)}
                              onDrop={(e) => {
                                e.preventDefault();
                                const appId = e.dataTransfer.getData('text/plain') || draggingAppId;
                                if (appId) onAddAppToFolder(folder.id, appId);
                                setDraggingAppId(null);
                                setDragOverTarget(null);
                                clearEdgeHover();
                              }}
                              onClick={() => setOpenFolderId(folder.id)}
                              onDoubleClick={(e) => e.stopPropagation()}
                              className={`touch-item group flex flex-col items-center gap-1.5 rounded-xl p-1 ${isTarget ? 'ring-2 ring-white/80' : ''}`}
                            >
                              <div
                                className="grid h-12 w-12 grid-cols-2 grid-rows-2 gap-1 rounded-[16px] border p-1.5 backdrop-blur-md"
                                style={{ backgroundColor: dockBg, borderColor: isDark ? 'rgba(255,255,255,0.14)' : 'rgba(24,24,27,0.12)' }}
                              >
                                {miniApps.map((m) => {
                                  const Icon = resolveGlyph(m.iconName);
                                  return (
                                    <div key={m.id} className="flex items-center justify-center rounded-md" style={{ backgroundColor: accentSoft, color: accentColor }}>
                                      <Icon className="h-2.5 w-2.5" strokeWidth={2} aria-hidden="true" />
                                    </div>
                                  );
                                })}
                              </div>
                              {state.grid.showLabels && <span className={`max-w-[70px] truncate text-[11px] font-medium ${homeTextClass}`}>{folder.name}</span>}
                            </button>
                          );
                        })}
                      </div>
                    )}

                    {/* Horizontal Pager Track (slides smoothly with finger swipe unless dragging an icon) */}
                    <div className="overflow-hidden">
                      <div
                        className={`flex ${isHomeSwiping ? '' : 'transition-transform duration-300 ease-out'}`}
                        style={{
                          transform: `translate3d(calc(-${activeHomePage * 100}% + ${homePagerOffsetX}px), 0, 0)`,
                        }}
                      >
                        {Array.from({ length: state.homePageCount }).map((_, pageIdx) => (
                          <div
                            key={pageIdx}
                            className="grid w-full shrink-0"
                            style={{
                              gridTemplateColumns: `repeat(${effectiveColumns}, minmax(0, 1fr))`,
                              columnGap: `${Math.max(4, state.grid.iconPadding - 2)}px`,
                              rowGap: `${Math.max(8, state.grid.iconPadding + 2)}px`,
                            }}
                          >
                            {Array.from({ length: Math.min(3, Math.max(2, state.grid.rows - 2)) * effectiveColumns }).map((_, slotIdx) => {
                              const row = Math.floor(slotIdx / effectiveColumns);
                              const col = slotIdx % effectiveColumns;
                              const occupant = homeApps.find((a) => {
                                const pos = state.homeItemPositions[a.id];
                                if (pos) return pos.pageIndex === pageIdx && pos.row === row && pos.col === col;
                                return pageIdx === 0 && homeApps.indexOf(a) === slotIdx;
                              });
                              const cellKey = `cell:${pageIdx}:${row}:${col}`;
                              const isCellTarget = dragOverTarget === cellKey;

                              if (!occupant) {
                                return (
                                  <div
                                    key={cellKey}
                                    onDragOver={(e) => {
                                      if (state.os.lockLayout) return;
                                      e.preventDefault();
                                      setDragOverTarget(cellKey);
                                    }}
                                    onDragLeave={() => {
                                      if (dragOverTarget === cellKey) setDragOverTarget(null);
                                    }}
                                    onDrop={(e) => {
                                      e.preventDefault();
                                      clearEdgeHover();
                                      const sourceId = e.dataTransfer.getData('text/plain') || draggingAppId;
                                      if (sourceId && !state.os.lockLayout) {
                                        onMoveAppToPage(sourceId, pageIdx, row, col);
                                        onNotify(`Moved to Page ${pageIdx + 1} (${row + 1},${col + 1})`);
                                      }
                                      setDraggingAppId(null);
                                      setDragOverTarget(null);
                                    }}
                                    className={`flex min-h-[68px] items-center justify-center rounded-xl transition-colors ${
                                      isCellTarget ? 'border border-dashed border-white/80 bg-white/15' : draggingAppId ? 'border border-dashed border-white/15' : ''
                                    }`}
                                  />
                                );
                              }

                              const app = occupant;
                              const iconCfg = getIconConfig(app.id);
                              const isTarget = dragOverTarget === `home:${app.id}` || isCellTarget;
                              return (
                                <div
                                  key={app.id}
                                  draggable={!state.os.lockLayout}
                                  onDragStart={(e) => {
                                    if (state.os.lockLayout) {
                                      e.preventDefault();
                                      onNotify('Layout is locked in Launcher settings');
                                      return;
                                    }
                                    cancelLongPress();
                                    homeGestureStartRef.current = null;
                                    setHomePagerOffsetX(0);
                                    setIsHomeSwiping(false);
                                    setDraggingAppId(app.id);
                                    e.dataTransfer.setData('text/plain', app.id);
                                  }}
                                  onDragEnd={() => {
                                    clearEdgeHover();
                                    setDraggingAppId(null);
                                    setDragOverTarget(null);
                                  }}
                                  onDragOver={(e) => {
                                    e.preventDefault();
                                    if (draggingAppId && draggingAppId !== app.id) setDragOverTarget(`home:${app.id}`);
                                  }}
                                  onDragLeave={() => setDragOverTarget(null)}
                                  onDrop={(e) => {
                                    e.preventDefault();
                                    clearEdgeHover();
                                    const sourceId = e.dataTransfer.getData('text/plain') || draggingAppId;
                                    if (sourceId && sourceId !== app.id && !state.os.lockLayout) {
                                      onMoveAppToPage(sourceId, pageIdx, row, col);
                                    }
                                    setDraggingAppId(null);
                                    setDragOverTarget(null);
                                  }}
                                  onDoubleClick={(e) => e.stopPropagation()}
                                  className={`group relative flex flex-col items-center rounded-xl transition-transform ${
                                    isTarget ? 'scale-105 ring-2 ring-white/70' : ''
                                  } ${draggingAppId === app.id ? 'opacity-45' : ''}`}
                                >
                                  <button
                                    type="button"
                                    onPointerDown={() => startLongPress(() => openContextMenu(app, 'home'))}
                                    onPointerUp={cancelLongPress}
                                    onPointerLeave={cancelLongPress}
                                    onClick={() => {
                                      setLaunchedFromVault(false);
                                      requestAppOpen(app);
                                    }}
                                    onContextMenu={(e) => {
                                      e.preventDefault();
                                      e.stopPropagation();
                                      openContextMenu(app, 'home');
                                    }}
                                    title="Swipe left/right to change page · Drag to edge to move · Hold for menu"
                                    className="touch-item flex flex-col items-center gap-1.5 rounded-xl p-1 cursor-grab active:cursor-grabbing"
                                  >
                                    <AppIconBadge
                                      app={app}
                                      theme={state.theme}
                                      shape={iconCfg.shape}
                                      iconPackId={iconCfg.iconPackId}
                                      size={state.grid.iconSize}
                                      materialYouAccent={accentColor}
                                      materialYouEnabled={state.materialYouEnabled}
                                      isLocked={state.lockedAppIds.includes(app.id) && state.pinLock.enabled}
                                      badgeCount={getBadgeCount(app.id)}
                                      badgeStyle={state.os.badgeStyle}
                                      normalized={state.grid.iconNormalization}
                                      surfaceTint={isDark ? '#1e2024' : '#f4f3f0'}
                                    />
                                    {state.grid.showLabels && (
                                      <span
                                        className={`max-w-[72px] font-medium ${homeLabelSizeClass} ${homeLabelClampClass} ${homeLabelShadowClass} ${
                                          homeLabelColorStyle ? '' : homeTextClass
                                        }`}
                                        style={homeLabelColorStyle ? { color: homeLabelColorStyle } : undefined}
                                      >
                                        {getAppLabel(app)}
                                      </span>
                                    )}
                                  </button>
                                  <button
                                    type="button"
                                    onClick={(e) => {
                                      e.stopPropagation();
                                      openContextMenu(app, 'home');
                                    }}
                                    aria-label={`Actions for ${getAppLabel(app)}`}
                                    className="absolute right-0.5 top-0 flex h-5 w-5 items-center justify-center rounded-full bg-black/60 text-white opacity-0 transition-opacity group-hover:opacity-100 focus-visible:opacity-100"
                                  >
                                    <MoreHorizontal className="h-3 w-3" aria-hidden="true" />
                                  </button>
                                </div>
                              );
                            })}
                          </div>
                        ))}
                      </div>
                    </div>

                    {/* Home Page Indicator Dots */}
                    <div className="mt-2 flex items-center justify-center gap-1.5">
                      {Array.from({ length: state.homePageCount }).map((_, idx) => (
                        <button
                          key={idx}
                          type="button"
                          onClick={() => setActiveHomePage(idx)}
                          aria-label={`Home page ${idx + 1}`}
                          className={`h-1.5 rounded-full transition-all ${
                            activeHomePage === idx ? 'w-4 bg-white/95' : 'w-1.5 bg-white/40 hover:bg-white/65'
                          }`}
                        />
                      ))}
                      {state.homePageCount < 8 && (
                        <button
                          type="button"
                          onClick={() => {
                            onAddHomePage();
                            setActiveHomePage(state.homePageCount);
                          }}
                          aria-label="Add blank home page"
                          title="Add blank home page"
                          className="ml-0.5 flex h-4 w-4 items-center justify-center rounded-full bg-white/20 text-[10px] font-bold text-white/85 hover:bg-white/35"
                        >
                          +
                        </button>
                      )}
                    </div>
                  </div>
                </div>
              )}

              {/* Bottom Search Pill + Draggable Dock */}
              <div className="flex flex-col gap-2" onDoubleClick={(e) => e.stopPropagation()}>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => onScreenChange('search')}
                    className="flex h-10 flex-1 items-center gap-2.5 rounded-full border px-3.5 text-left text-xs backdrop-blur-md"
                    style={{ backgroundColor: dockBg, borderColor: isDark ? 'rgba(255,255,255,0.12)' : 'rgba(24,24,27,0.10)', color: isDark ? '#d4d4d8' : '#3f3f46' }}
                  >
                    <Search className="h-3.5 w-3.5 shrink-0" style={{ color: accentColor }} aria-hidden="true" />
                    <span className="truncate">Search apps, files, settings, or math</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => setHomeMenuOpen(true)}
                    title="Home screen menu"
                    aria-label="Home screen menu"
                    className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full border backdrop-blur-md"
                    style={{ backgroundColor: dockBg, borderColor: isDark ? 'rgba(255,255,255,0.12)' : 'rgba(24,24,27,0.10)', color: isDark ? '#f4f4f5' : '#18181b' }}
                  >
                    <Settings className="h-4 w-4" aria-hidden="true" />
                  </button>
                </div>

                {!state.os.textOnlyMode && state.os.dockVisible && (
                  <div className="space-y-1">
                    <div
                      onDragOver={(e) => {
                        e.preventDefault();
                        setDragOverTarget('dock');
                      }}
                      onDragLeave={() => setDragOverTarget(null)}
                      onDrop={(e) => {
                        e.preventDefault();
                        const sourceId = e.dataTransfer.getData('text/plain') || draggingAppId;
                        if (sourceId) onDropAppToDock(sourceId);
                        setDraggingAppId(null);
                        setDragOverTarget(null);
                      }}
                      className={`grid items-center rounded-[22px] border px-2 py-2 backdrop-blur-md ${dragOverTarget === 'dock' ? 'ring-2 ring-white/75' : ''}`}
                      style={{
                        backgroundColor: dockBg,
                        borderColor: isDark ? 'rgba(255,255,255,0.12)' : 'rgba(24,24,27,0.10)',
                        gridTemplateColumns: `repeat(${Math.max(
                          (dockPage === 1 && state.os.dockScrollablePages
                            ? homeApps.slice(0, state.grid.dockSize)
                            : dockApps
                          ).length,
                          1
                        )}, minmax(0, 1fr))`,
                      }}
                    >
                      {(dockPage === 1 && state.os.dockScrollablePages
                        ? homeApps.slice(0, state.grid.dockSize)
                        : dockApps
                      ).map((app) => {
                        const iconCfg = getIconConfig(app.id);
                        return (
                          <button
                            key={app.id}
                            type="button"
                            draggable={!state.os.lockLayout}
                            onDragStart={(e) => {
                              if (state.os.lockLayout) {
                                e.preventDefault();
                                return;
                              }
                              cancelLongPress();
                              setDraggingAppId(app.id);
                              e.dataTransfer.setData('text/plain', app.id);
                            }}
                            onDragEnd={() => {
                              setDraggingAppId(null);
                              setDragOverTarget(null);
                            }}
                            onDragOver={(e) => e.preventDefault()}
                            onDrop={(e) => {
                              e.preventDefault();
                              e.stopPropagation();
                              const sourceId = e.dataTransfer.getData('text/plain') || draggingAppId;
                              if (sourceId && sourceId !== app.id) onDropAppToDock(sourceId, app.id);
                              setDraggingAppId(null);
                              setDragOverTarget(null);
                            }}
                            onPointerDown={() => startLongPress(() => openContextMenu(app, 'dock'))}
                            onPointerUp={cancelLongPress}
                            onPointerLeave={cancelLongPress}
                            onClick={() => requestAppOpen(app)}
                            onContextMenu={(e) => {
                              e.preventDefault();
                              openContextMenu(app, 'dock');
                            }}
                            className="touch-item flex flex-col items-center justify-center gap-1 py-0.5 cursor-grab"
                          >
                            <AppIconBadge
                              app={app}
                              theme={state.theme}
                              shape={iconCfg.shape}
                              iconPackId={iconCfg.iconPackId}
                              size={state.grid.iconSize === 'lg' ? 'md' : state.grid.iconSize}
                              materialYouAccent={accentColor}
                              materialYouEnabled={state.materialYouEnabled}
                              isLocked={state.lockedAppIds.includes(app.id) && state.pinLock.enabled}
                              badgeCount={getBadgeCount(app.id)}
                              badgeStyle={state.os.badgeStyle}
                              normalized={state.grid.iconNormalization}
                              surfaceTint={isDark ? '#1e2024' : '#f4f3f0'}
                            />
                            {state.grid.showDockLabels && <span className={`max-w-[60px] truncate text-[10px] font-medium ${isDark ? 'text-zinc-200' : 'text-zinc-800'}`}>{getAppLabel(app)}</span>}
                          </button>
                        );
                      })}
                    </div>
                    {state.os.dockScrollablePages && (
                      <div className="flex items-center justify-center gap-1.5">
                        {[0, 1].map((pg) => (
                          <button
                            key={pg}
                            type="button"
                            onClick={() => setDockPage(pg)}
                            aria-label={`Dock page ${pg + 1}`}
                            className={`h-1.5 rounded-full transition-all ${
                              dockPage === pg ? 'w-4 bg-white/90' : 'w-1.5 bg-white/40'
                            }`}
                          />
                        ))}
                      </div>
                    )}
                  </div>
                )}
              </div>
            </div>
          )}

          {/* APP DRAWER (Smooth vertical drag from handle/header OR anywhere when scrolled to top) */}
          {screen === 'drawer' && (
            <div
              onPointerMove={handleDrawerPointerMove}
              onPointerUp={handleDrawerPointerEnd}
              onPointerCancel={handleDrawerPointerEnd}
              className={`animate-sheet-in relative z-20 flex min-h-0 flex-1 flex-col backdrop-blur-xl ${
                isDrawerDragging ? '' : 'transition-transform duration-200 ease-out'
              }`}
              style={{
                transform: drawerDragY > 0 ? `translate3d(0, ${drawerDragY}px, 0)` : undefined,
                opacity: drawerDragY > 0 ? Math.max(0.45, 1 - drawerDragY / 480) : 1,
                backgroundColor:
                  state.theme === 'amoled'
                    ? `rgba(0,0,0,${(state.os.drawerOpacity / 100).toFixed(2)})`
                    : isDark
                    ? `rgba(18,19,22,${(state.os.drawerOpacity / 100).toFixed(2)})`
                    : `rgba(247,246,243,${(state.os.drawerOpacity / 100).toFixed(2)})`,
              }}
            >
              <div
                onPointerDown={(e) => handleDrawerPointerDown(e, true)}
                className="shrink-0 space-y-2.5 border-b border-zinc-200/80 px-4 pb-3 pt-1.5 dark:border-zinc-800/80 cursor-grab active:cursor-grabbing"
              >
                <div className="mx-auto h-1 w-10 rounded-full bg-zinc-500/45" aria-hidden="true" />
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => onScreenChange('search')}
                    className={`flex h-9 flex-1 items-center gap-2 rounded-xl border px-3 text-left text-xs ${isDark ? 'border-zinc-800 bg-zinc-900/90 text-zinc-400' : 'border-zinc-300/80 bg-white/90 text-zinc-500'}`}
                  >
                    <Search className="h-3.5 w-3.5 shrink-0" style={{ color: accentColor }} aria-hidden="true" />
                    <span className="truncate">Search installed apps</span>
                  </button>
                  <button type="button" onClick={() => setNewFolderOpen((v) => !v)} aria-label="New folder" className={`flex h-9 w-9 items-center justify-center rounded-xl border ${isDark ? 'border-zinc-800 bg-zinc-900' : 'border-zinc-300 bg-white'}`}>
                    <FolderPlus className="h-4 w-4" aria-hidden="true" />
                  </button>
                </div>

                {newFolderOpen && (
                  <form
                    onSubmit={(e) => {
                      e.preventDefault();
                      const clean = newFolderName.trim();
                      if (!clean) return;
                      onCreateFolder(clean);
                      setNewFolderName('');
                      setNewFolderOpen(false);
                    }}
                    className="flex items-center gap-2"
                  >
                    <input
                      type="text"
                      value={newFolderName}
                      onChange={(e) => setNewFolderName(e.target.value)}
                      placeholder="Folder name"
                      maxLength={24}
                      className={`h-8 flex-1 rounded-lg border px-2.5 text-xs ${isDark ? 'border-zinc-700 bg-zinc-900 text-zinc-100' : 'border-zinc-300 bg-white text-zinc-900'}`}
                    />
                    <button type="submit" className="h-8 rounded-lg px-3 text-xs font-medium" style={{ backgroundColor: accentColor, color: onAccent }}>
                      Create
                    </button>
                  </form>
                )}

                <div className="flex items-center justify-between gap-2">
                  <div className={`flex items-center gap-0.5 rounded-lg p-0.5 ${isDark ? 'bg-zinc-900' : 'bg-zinc-200/75'}`}>
                    {(['alpha', 'recent', 'usage'] as DrawerSortMode[]).map((mode) => (
                      <button
                        key={mode}
                        type="button"
                        onClick={() => onChangeSort(mode)}
                        className={`rounded-md px-2.5 py-1 text-[11px] font-medium ${state.drawerSort === mode ? (isDark ? 'bg-zinc-800 text-zinc-100' : 'bg-white text-zinc-900 shadow-xs') : 'text-zinc-500'}`}
                      >
                        {mode === 'alpha' ? 'A–Z' : mode === 'recent' ? 'Recent' : 'Usage'}
                      </button>
                    ))}
                  </div>
                  <button
                    type="button"
                    onClick={onToggleCategoryGrouping}
                    className="rounded-lg border px-2.5 py-1 text-[11px] font-medium"
                    style={state.groupByCategory ? { backgroundColor: accentSoft, borderColor: accentColor, color: accentColor } : { borderColor: isDark ? '#27272a' : '#d4d4d8', color: isDark ? '#a1a1aa' : '#52525b' }}
                  >
                    Categories
                  </button>
                </div>

                {!state.os.usageAccessGranted && (state.drawerSort === 'recent' || state.drawerSort === 'usage') && (
                  <div className="flex items-center justify-between gap-2 rounded-lg border border-amber-500/35 bg-amber-500/10 px-2.5 py-1.5 text-[10px]">
                    <span>Usage Access needed for recent/most-used sorting.</span>
                    <button type="button" onClick={() => onUpdateOs({ usageAccessGranted: true })} className="font-semibold underline">
                      Grant
                    </button>
                  </div>
                )}
              </div>

              <div className="relative flex min-h-0 flex-1">
                <div
                  ref={drawerScrollRef}
                  onPointerDown={(e) => handleDrawerPointerDown(e, false)}
                  className="thin-scroll flex-1 overflow-y-auto px-4 pb-6 pr-8 pt-3"
                >
                  {state.folders.length > 0 && (
                    <div className="mb-4">
                      <div className="mb-2 text-[11px] font-medium text-zinc-500">Custom folders · {state.folders.length}</div>
                      <div className={`grid gap-2 ${isDrawerWide ? 'grid-cols-3' : 'grid-cols-2'}`}>
                        {state.folders.map((folder) => (
                          <button
                            key={folder.id}
                            type="button"
                            onClick={() => setOpenFolderId(folder.id)}
                            className={`flex items-center gap-2.5 rounded-xl border px-3 py-2 text-left ${isDark ? 'border-zinc-800 bg-zinc-900/70' : 'border-zinc-200 bg-white'}`}
                          >
                            <Folder className="h-4 w-4 shrink-0" style={{ color: accentColor }} aria-hidden="true" />
                            <div className="min-w-0 flex-1">
                              <div className="truncate text-xs font-medium">{folder.name}</div>
                              <div className="text-[10px] tabular-nums text-zinc-500">{folder.appIds.length} apps</div>
                            </div>
                          </button>
                        ))}
                      </div>
                    </div>
                  )}

                  {state.groupByCategory ? (
                    <div className="space-y-5">
                      {categorizedDrawer.map(([category, apps]) => (
                        <section key={category}>
                          <div className="mb-2 flex items-center justify-between border-b border-zinc-500/20 pb-1 text-[11px] font-medium text-zinc-500">
                            <span>{category}</span>
                            <span className="tabular-nums">{apps.length}</span>
                          </div>
                          <div className="grid gap-2" style={{ gridTemplateColumns: `repeat(${drawerColumns}, minmax(0, 1fr))` }}>
                            {apps.map((app) => {
                              const cfg = getIconConfig(app.id);
                              return (
                                <DrawerAppTile
                                  key={app.id}
                                  app={app}
                                  label={getAppLabel(app)}
                                  state={state}
                                  iconPackId={cfg.iconPackId}
                                  shape={cfg.shape}
                                  badgeCount={getBadgeCount(app.id)}
                                  accentColor={accentColor}
                                  isDark={isDark}
                                  onLongPress={() => openContextMenu(app, 'drawer')}
                                  onOpen={() => requestAppOpen(app)}
                                  onMenu={() => openContextMenu(app, 'drawer')}
                                />
                              );
                            })}
                          </div>
                        </section>
                      ))}
                    </div>
                  ) : (
                    <div className="grid gap-x-2 gap-y-3" style={{ gridTemplateColumns: `repeat(${drawerColumns}, minmax(0, 1fr))` }}>
                      {visibleDrawerApps.map((app, idx) => {
                        const letter = getAppLabel(app).charAt(0).toUpperCase();
                        const prevLetter = idx > 0 ? getAppLabel(visibleDrawerApps[idx - 1]).charAt(0).toUpperCase() : null;
                        const cfg = getIconConfig(app.id);
                        return (
                          <div key={app.id} data-letter={state.drawerSort === 'alpha' && letter !== prevLetter ? letter : undefined}>
                            <DrawerAppTile
                              app={app}
                              label={getAppLabel(app)}
                              state={state}
                              iconPackId={cfg.iconPackId}
                              shape={cfg.shape}
                              badgeCount={getBadgeCount(app.id)}
                              accentColor={accentColor}
                              isDark={isDark}
                              metaHint={
                                state.drawerSort === 'usage' && state.os.usageAccessGranted
                                  ? `${state.usageCounts[app.id] ?? 0} opens`
                                  : state.drawerSort === 'recent' && state.os.usageAccessGranted
                                  ? formatLastUsed(state.lastUsedTimestamps[app.id])
                                  : undefined
                              }
                              onLongPress={() => openContextMenu(app, 'drawer')}
                              onOpen={() => requestAppOpen(app)}
                              onMenu={() => openContextMenu(app, 'drawer')}
                            />
                          </div>
                        );
                      })}
                    </div>
                  )}

                  {bloatwareApps.length > 0 && (
                    <div className="mt-6 flex items-center justify-between border-t border-zinc-500/20 pt-3 text-[11px] text-zinc-500">
                      <span>{state.hideBloatware ? `${bloatwareApps.length} bloatware hidden` : `Showing ${bloatwareApps.length} bloatware`}</span>
                      <button type="button" onClick={onToggleHideBloatware} className="font-medium underline" style={{ color: accentColor }}>
                        {state.hideBloatware ? 'Show' : 'Hide'}
                      </button>
                    </div>
                  )}
                </div>

                {/* A-Z Rail */}
                <div className="no-scrollbar absolute bottom-3 right-1 top-2 flex w-5 flex-col items-center justify-between overflow-y-auto py-1">
                  {ALPHABET.map((letter) => {
                    const has = availableLetters.has(letter);
                    return (
                      <button
                        key={letter}
                        type="button"
                        disabled={!has}
                        onClick={() => scrollToLetter(letter)}
                        className={`flex h-3.5 w-4 items-center justify-center rounded text-[9px] font-medium ${activeLetter === letter ? 'font-semibold' : has ? (isDark ? 'text-zinc-300' : 'text-zinc-700') : 'opacity-25'}`}
                        style={activeLetter === letter ? { backgroundColor: accentColor, color: onAccent } : undefined}
                      >
                        {letter}
                      </button>
                    );
                  })}
                </div>
                {activeLetter && (
                  <div className="pointer-events-none absolute right-9 top-1/2 flex h-11 w-11 -translate-y-1/2 items-center justify-center rounded-xl font-display text-lg font-semibold shadow-lg" style={{ backgroundColor: accentColor, color: onAccent }}>
                    {activeLetter}
                  </div>
                )}
              </div>
            </div>
          )}

          {/* UNIVERSAL SEARCH */}
          {screen === 'search' && (
            <div
              className={`animate-sheet-in relative z-20 flex min-h-0 flex-1 ${state.os.searchBarPosition === 'bottom' ? 'flex-col-reverse' : 'flex-col'} backdrop-blur-xl`}
              style={{ backgroundColor: state.theme === 'amoled' ? '#000000' : isDark ? 'rgba(18,19,22,0.96)' : 'rgba(247,246,243,0.97)' }}
            >
              <div className={`flex shrink-0 items-center gap-2 px-4 py-2.5 ${state.os.searchBarPosition === 'bottom' ? 'border-t border-zinc-200/80 dark:border-zinc-800/80' : 'border-b border-zinc-200/80 dark:border-zinc-800/80'}`}>
                <button type="button" onClick={() => onScreenChange('home')} aria-label="Back to home" className="flex h-9 w-9 items-center justify-center rounded-xl">
                  <ArrowLeft className="h-4 w-4" aria-hidden="true" />
                </button>
                <div className="relative flex-1">
                  <Search className="pointer-events-none absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2" style={{ color: accentColor }} aria-hidden="true" />
                  <input
                    ref={searchInputRef}
                    type="text"
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                    placeholder="Try: 24 * 7, 10 km to mi, wifi, invoice"
                    className={`h-9 w-full rounded-xl border pl-8 pr-8 text-xs focus:outline-none ${isDark ? 'border-zinc-800 bg-zinc-900 text-zinc-100' : 'border-zinc-300 bg-white text-zinc-900'}`}
                  />
                  {searchQuery && (
                    <button type="button" onClick={() => setSearchQuery('')} aria-label="Clear search" className="absolute right-2 top-1/2 -translate-y-1/2 text-zinc-400">
                      <X className="h-3.5 w-3.5" aria-hidden="true" />
                    </button>
                  )}
                </div>
              </div>

              <div className="thin-scroll flex-1 space-y-5 overflow-y-auto px-4 pb-6 pt-3">
                {unitResult && (
                  <section className="rounded-2xl border p-3.5" style={{ backgroundColor: accentSoft, borderColor: accentColor }}>
                    <div className="text-[11px] font-medium opacity-80">Unit Converter · {unitResult.inputLabel}</div>
                    <div className="mt-1 font-display text-2xl font-semibold tabular-nums">= {unitResult.outputLabel}</div>
                  </section>
                )}
                {calcResult && (
                  <section className="rounded-2xl border p-3.5" style={{ backgroundColor: accentSoft, borderColor: accentColor }}>
                    <div className="flex items-center justify-between gap-2">
                      <div className="flex items-center gap-2 text-[11px] font-medium">
                        <Calculator className="h-4 w-4" style={{ color: accentColor }} aria-hidden="true" />
                        <span>{calcResult.expression}</span>
                      </div>
                      <button
                        type="button"
                        onClick={() => {
                          navigator.clipboard?.writeText(calcResult.formatted);
                          setCopiedCalc(true);
                          window.setTimeout(() => setCopiedCalc(false), 1200);
                        }}
                        className="flex items-center gap-1 rounded-lg px-2 py-1 text-[11px] font-medium"
                        style={{ backgroundColor: accentColor, color: onAccent }}
                      >
                        {copiedCalc ? <Check className="h-3 w-3" /> : <Copy className="h-3 w-3" />}
                        <span>{copiedCalc ? 'Copied' : 'Copy'}</span>
                      </button>
                    </div>
                    <div className="mt-1 font-display text-2xl font-semibold tabular-nums">= {calcResult.formatted}</div>
                  </section>
                )}
                {!searchQuery.trim() && (
                  <div className="flex flex-wrap gap-1.5">
                    {['128 * 4 + 32', '10 km to mi', '72 f to c', 'wifi', 'invoice'].map((s) => (
                      <button key={s} type="button" onClick={() => setSearchQuery(s)} className={`rounded-lg border px-2.5 py-1 text-[11px] font-medium ${isDark ? 'border-zinc-800 bg-zinc-900/70' : 'border-zinc-200 bg-white'}`}>
                        {s}
                      </button>
                    ))}
                  </div>
                )}
                {searchResults.apps.length > 0 && (
                  <section>
                    <div className="mb-2 text-[11px] font-medium text-zinc-500">Apps · {searchResults.apps.length}</div>
                    <div className="grid grid-cols-4 gap-2">
                      {searchResults.apps.slice(0, 12).map((app) => {
                        const cfg = getIconConfig(app.id);
                        return (
                          <DrawerAppTile
                            key={app.id}
                            app={app}
                            label={getAppLabel(app)}
                            state={state}
                            iconPackId={cfg.iconPackId}
                            shape={cfg.shape}
                            badgeCount={getBadgeCount(app.id)}
                            accentColor={accentColor}
                            isDark={isDark}
                            onLongPress={() => openContextMenu(app, 'drawer')}
                            onOpen={() => requestAppOpen(app)}
                            onMenu={() => openContextMenu(app, 'drawer')}
                          />
                        );
                      })}
                    </div>
                  </section>
                )}
                {searchResults.shortcuts.length > 0 && (
                  <section>
                    <div className="mb-2 text-[11px] font-medium text-zinc-500">Settings shortcuts</div>
                    <div className={`divide-y rounded-xl border ${isDark ? 'divide-zinc-800 border-zinc-800 bg-zinc-900/50' : 'divide-zinc-200 border-zinc-200 bg-white'}`}>
                      {searchResults.shortcuts.map((s) => {
                        const Icon = resolveGlyph(s.iconName);
                        return (
                          <button key={s.id} type="button" onClick={() => { setLaunchedApp(null); setLaunchedShortcut(s); }} className="flex w-full items-center gap-3 px-3 py-2.5 text-left">
                            <Icon className="h-4 w-4 shrink-0" style={{ color: accentColor }} aria-hidden="true" />
                            <div className="min-w-0 flex-1">
                              <div className="truncate text-xs font-medium">{s.title}</div>
                              <div className="truncate text-[10px] text-zinc-500">{s.subtitle}</div>
                            </div>
                          </button>
                        );
                      })}
                    </div>
                  </section>
                )}
                {searchResults.files.length > 0 && (
                  <section>
                    <div className="mb-2 text-[11px] font-medium text-zinc-500">Local files</div>
                    <div className={`divide-y rounded-xl border ${isDark ? 'divide-zinc-800 border-zinc-800 bg-zinc-900/50' : 'divide-zinc-200 border-zinc-200 bg-white'}`}>
                      {searchResults.files.map((f) => (
                        <button key={f.id} type="button" onClick={() => onNotify(`Opened ${f.name}`)} className="flex w-full items-center gap-3 px-3 py-2.5 text-left">
                          <FileText className="h-4 w-4 shrink-0 text-zinc-400" aria-hidden="true" />
                          <div className="min-w-0 flex-1">
                            <div className="truncate text-xs font-medium">{f.name}</div>
                            <div className="text-[10px] text-zinc-500">{f.sizeLabel} · {f.modifiedLabel}</div>
                          </div>
                        </button>
                      ))}
                    </div>
                  </section>
                )}
                <section>
                  <div className="mb-2 flex items-center justify-between text-[11px]">
                    <span className="font-medium text-zinc-500">Contacts</span>
                    <button type="button" onClick={onToggleContactsPermission} className="font-medium underline" style={{ color: accentColor }}>
                      {state.contactsPermissionGranted ? 'Revoke' : 'Grant permission'}
                    </button>
                  </div>
                  {!state.contactsPermissionGranted ? (
                    <div className="flex items-center gap-3 rounded-xl border border-dashed border-zinc-500/40 p-3 text-xs text-zinc-500">
                      <Users className="h-4 w-4 shrink-0" aria-hidden="true" />
                      <span>Not accessed until explicitly granted.</span>
                    </div>
                  ) : (
                    <div className={`divide-y rounded-xl border ${isDark ? 'divide-zinc-800 border-zinc-800 bg-zinc-900/50' : 'divide-zinc-200 border-zinc-200 bg-white'}`}>
                      {searchResults.contacts.map((c) => (
                        <button key={c.id} type="button" onClick={() => onNotify(`Prepared call intent for ${c.name}`)} className="flex w-full items-center gap-3 px-3 py-2.5 text-left">
                          <UserCheck className="h-4 w-4 shrink-0" style={{ color: accentColor }} aria-hidden="true" />
                          <div>
                            <div className="text-xs font-medium">{c.name}</div>
                            <div className="text-[10px] text-zinc-500 tabular-nums">{c.phone}</div>
                          </div>
                        </button>
                      ))}
                    </div>
                  )}
                </section>
              </div>
            </div>
          )}

          {/* HIDDEN APPS VAULT (PIN / Biometric protected, launch while hidden, Recents flags note) */}
          {screen === 'hidden' && (
            <HiddenVaultScreen
              state={state}
              hiddenApps={hiddenApps}
              installedApps={installedApps}
              isDark={isDark}
              accentColor={accentColor}
              onAccent={onAccent}
              getAppLabel={getAppLabel}
              onBack={() => {
                if (state.os.relockVaultOnExit) setHiddenUnlocked(false);
                onScreenChange('home');
              }}
              onRelockNow={() => {
                setHiddenUnlocked(false);
                onScreenChange('home');
                onNotify('Hidden vault locked');
              }}
              onLaunchHiddenApp={(app) => {
                setLaunchedFromVault(true);
                onLaunchApp(app.id);
                setLaunchedShortcut(null);
                setLaunchedApp(app);
                if (state.os.hiddenVaultExcludeRecents) {
                  onNotify(`Launched ${getAppLabel(app)} with FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS`);
                }
              }}
              onToggleHidden={onToggleHidden}
              onUpdateOs={onUpdateOs}
              onUpdatePinLock={onUpdatePinLock}
              onNotify={onNotify}
            />
          )}

          {/* FOLDER OVERLAY */}
          {openFolder && (
            <div className="absolute inset-0 z-30 flex items-center justify-center bg-black/55 p-5 backdrop-blur-sm">
              <div className={`animate-modal-in w-full max-w-[300px] rounded-3xl border p-4 shadow-2xl ${isDark ? 'border-zinc-800 bg-zinc-900/95' : 'border-zinc-200 bg-white/95'}`}>
                <div className="mb-3 flex items-center justify-between">
                  <div>
                    <h4 className="text-sm font-semibold">{openFolder.name}</h4>
                    <p className="text-[10px] tabular-nums text-zinc-500">{openFolder.appIds.length} apps</p>
                  </div>
                  <div className="flex items-center gap-1">
                    <button type="button" onClick={() => { onDeleteFolder(openFolder.id); setOpenFolderId(null); }} aria-label="Delete folder" className="flex h-8 w-8 items-center justify-center rounded-lg text-zinc-400 hover:text-red-400">
                      <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                    </button>
                    <button type="button" onClick={() => setOpenFolderId(null)} aria-label="Close folder" className="flex h-8 w-8 items-center justify-center rounded-lg text-zinc-400">
                      <X className="h-4 w-4" aria-hidden="true" />
                    </button>
                  </div>
                </div>
                <div className="grid grid-cols-3 gap-3">
                  {openFolder.appIds.map((id) => {
                    const app = appById.get(id);
                    if (!app) return null;
                    const cfg = getIconConfig(app.id);
                    return (
                      <DrawerAppTile
                        key={app.id}
                        app={app}
                        label={getAppLabel(app)}
                        state={state}
                        iconPackId={cfg.iconPackId}
                        shape={cfg.shape}
                        badgeCount={getBadgeCount(app.id)}
                        accentColor={accentColor}
                        isDark={isDark}
                        onLongPress={() => openContextMenu(app, 'drawer')}
                        onOpen={() => requestAppOpen(app)}
                        onMenu={() => openContextMenu(app, 'drawer')}
                      />
                    );
                  })}
                </div>
              </div>
            </div>
          )}

          {/* APP CONTEXT MENU (Remove, Uninstall, App info, Add to Home, Rename, Folder, Lock, Hide, Icon overrides) */}
          {contextApp && (
            <div className="absolute inset-0 z-40 flex items-end bg-black/55 backdrop-blur-xs" onClick={() => setContextAppId(null)}>
              <div onClick={(e) => e.stopPropagation()} className={`animate-sheet-in max-h-[88%] w-full overflow-y-auto rounded-t-3xl border-t p-4 ${isDark ? 'border-zinc-800 bg-zinc-900 text-zinc-100' : 'border-zinc-200 bg-white text-zinc-900'}`}>
                <div className="mb-3 flex items-center justify-between gap-3">
                  <div className="flex min-w-0 items-center gap-3">
                    <AppIconBadge app={contextApp} theme={state.theme} shape={getIconConfig(contextApp.id).shape} iconPackId={getIconConfig(contextApp.id).iconPackId} size="sm" materialYouAccent={accentColor} materialYouEnabled={state.materialYouEnabled} />
                    <div className="min-w-0">
                      <div className="truncate text-sm font-semibold">{getAppLabel(contextApp)}</div>
                      <div className="truncate font-mono text-[10px] text-zinc-500">{contextApp.packageName}</div>
                    </div>
                  </div>
                  <button type="button" onClick={() => setContextAppId(null)} aria-label="Close menu"><X className="h-4 w-4" aria-hidden="true" /></button>
                </div>

                {/* Primary Android Launcher Actions Row */}
                <div className="mb-3 grid grid-cols-3 gap-1.5 text-[11px]">
                  {contextSource !== 'drawer' ? (
                    <button
                      type="button"
                      onClick={() => {
                        onRemoveFromHomeOrDock(contextApp.id);
                        setContextAppId(null);
                      }}
                      className={`flex flex-col items-center gap-1 rounded-xl border py-2 ${isDark ? 'border-zinc-800 hover:bg-zinc-800' : 'border-zinc-200 hover:bg-zinc-100'}`}
                    >
                      <X className="h-4 w-4" style={{ color: accentColor }} aria-hidden="true" />
                      <span>Remove</span>
                    </button>
                  ) : (
                    <button
                      type="button"
                      onClick={() => {
                        onToggleHome(contextApp.id);
                        setContextAppId(null);
                      }}
                      className={`flex flex-col items-center gap-1 rounded-xl border py-2 ${isDark ? 'border-zinc-800 hover:bg-zinc-800' : 'border-zinc-200 hover:bg-zinc-100'}`}
                    >
                      <Home className="h-4 w-4" style={{ color: accentColor }} aria-hidden="true" />
                      <span>{state.homeAppIds.includes(contextApp.id) ? 'Off home' : 'Add to home'}</span>
                    </button>
                  )}

                  <button
                    type="button"
                    onClick={() => {
                      setAppInfoAppId(contextApp.id);
                      setContextAppId(null);
                    }}
                    className={`flex flex-col items-center gap-1 rounded-xl border py-2 ${isDark ? 'border-zinc-800 hover:bg-zinc-800' : 'border-zinc-200 hover:bg-zinc-100'}`}
                  >
                    <Info className="h-4 w-4" style={{ color: accentColor }} aria-hidden="true" />
                    <span>App info</span>
                  </button>

                  <button
                    type="button"
                    disabled={Boolean(contextApp.isSystem)}
                    onClick={() => {
                      if (contextApp.isSystem) return;
                      setUninstallAppId(contextApp.id);
                      setContextAppId(null);
                    }}
                    title={contextApp.isSystem ? 'Protected system app' : 'Uninstall app'}
                    className={`flex flex-col items-center gap-1 rounded-xl border py-2 disabled:cursor-not-allowed disabled:opacity-35 ${isDark ? 'border-zinc-800 hover:bg-red-500/10' : 'border-zinc-200 hover:bg-red-50'}`}
                  >
                    <Trash2 className="h-4 w-4 text-red-400" aria-hidden="true" />
                    <span>{contextApp.isSystem ? 'System' : 'Uninstall'}</span>
                  </button>
                </div>

                {/* Label Rename */}
                <form
                  onSubmit={(e) => {
                    e.preventDefault();
                    onRenameApp(contextApp.id, renameDraft);
                    setContextAppId(null);
                  }}
                  className="mb-3 flex items-center gap-2"
                >
                  <input
                    type="text"
                    value={renameDraft}
                    onChange={(e) => setRenameDraft(e.target.value)}
                    placeholder={`Rename (${contextApp.label})`}
                    maxLength={20}
                    className={`h-8 flex-1 rounded-lg border px-2.5 text-xs ${isDark ? 'border-zinc-700 bg-zinc-950 text-zinc-100' : 'border-zinc-300 bg-zinc-50 text-zinc-900'}`}
                  />
                  <button type="submit" className="h-8 rounded-lg px-3 text-[11px] font-medium" style={{ backgroundColor: accentColor, color: onAccent }}>
                    Save label
                  </button>
                </form>

                {/* Per-App Icon Overrides */}
                <div className="mb-3 space-y-1.5 border-b border-zinc-200 pb-3 dark:border-zinc-800">
                  <div className="flex items-center justify-between text-[10px] text-zinc-500">
                    <span>Icon pack & shape override</span>
                    <button type="button" onClick={() => onSetAppIconOverride(contextApp.id, null)} className="underline">Reset</button>
                  </div>
                  <div className="flex flex-wrap gap-1">
                    {ICON_PACK_PRESETS.map((p) => (
                      <button key={p.id} type="button" onClick={() => onSetAppIconOverride(contextApp.id, { iconPackId: p.id })} className="rounded-md border px-2 py-0.5 text-[10px]" style={state.os.perAppIconOverrides[contextApp.id]?.iconPackId === p.id ? { borderColor: accentColor, color: accentColor } : { borderColor: isDark ? '#3f3f46' : '#d4d4d8' }}>
                        {p.name.replace(' Pack', '')}
                      </button>
                    ))}
                  </div>
                  <div className="flex flex-wrap gap-1">
                    {(['squircle', 'rounded', 'circle', 'teardrop', 'hexagon'] as IconShape[]).map((sh) => (
                      <button key={sh} type="button" onClick={() => onSetAppIconOverride(contextApp.id, { shape: sh })} className="rounded-md border px-2 py-0.5 text-[10px] capitalize" style={state.os.perAppIconOverrides[contextApp.id]?.shape === sh ? { borderColor: accentColor, color: accentColor } : { borderColor: isDark ? '#3f3f46' : '#d4d4d8' }}>
                        {sh}
                      </button>
                    ))}
                  </div>
                </div>

                <div className="grid grid-cols-3 gap-1.5 text-[11px]">
                  <button type="button" onClick={() => { onToggleDock(contextApp.id); setContextAppId(null); }} className={`rounded-xl border px-2 py-2 ${isDark ? 'border-zinc-800' : 'border-zinc-200'}`}>
                    {state.dockAppIds.includes(contextApp.id) ? 'Unpin dock' : 'Pin dock'}
                  </button>
                  <button type="button" onClick={() => { onToggleHidden(contextApp.id); setContextAppId(null); }} className={`rounded-xl border px-2 py-2 ${isDark ? 'border-zinc-800' : 'border-zinc-200'}`}>
                    {state.hiddenAppIds.includes(contextApp.id) ? 'Unhide' : 'Hide'}
                  </button>
                  <button type="button" onClick={() => { onToggleLocked(contextApp.id); setContextAppId(null); }} className={`inline-flex items-center justify-center gap-1 rounded-xl border px-2 py-2 ${isDark ? 'border-zinc-800' : 'border-zinc-200'}`}>
                    {state.lockedAppIds.includes(contextApp.id) ? <Unlock className="h-3 w-3" /> : <Lock className="h-3 w-3" />}
                    <span>{state.lockedAppIds.includes(contextApp.id) ? 'Unlock' : 'Lock'}</span>
                  </button>
                </div>

                {state.folders.length > 0 && (
                  <div className="mt-3 flex flex-wrap gap-1.5">
                    {state.folders.map((f) => {
                      const inFolder = f.appIds.includes(contextApp.id);
                      return (
                        <button key={f.id} type="button" onClick={() => onToggleAppInFolder(f.id, contextApp.id)} className="flex items-center gap-1 rounded-lg border px-2.5 py-1 text-[10px]" style={inFolder ? { backgroundColor: accentSoft, borderColor: accentColor, color: accentColor } : { borderColor: isDark ? '#3f3f46' : '#d4d4d8' }}>
                          {inFolder && <Check className="h-3 w-3" aria-hidden="true" />}
                          <span>{f.name}</span>
                        </button>
                      );
                    })}
                  </div>
                )}
              </div>
            </div>
          )}

          {/* SIMULATED APP / SHORTCUT LAUNCH */}
          {(launchedApp || launchedShortcut) && (
            <div className={`animate-modal-in absolute inset-0 z-30 flex flex-col justify-between p-6 ${state.theme === 'amoled' ? 'bg-black text-zinc-100' : isDark ? 'bg-zinc-950 text-zinc-100' : 'bg-[#f8f7f4] text-zinc-900'}`}>
              <div className="pt-8">
                {launchedApp ? (
                  <>
                    <AppIconBadge app={launchedApp} theme={state.theme} shape={getIconConfig(launchedApp.id).shape} iconPackId={getIconConfig(launchedApp.id).iconPackId} size="lg" materialYouAccent={accentColor} materialYouEnabled={state.materialYouEnabled} />
                    <h3 className="mt-4 font-display text-2xl font-semibold">{getAppLabel(launchedApp)}</h3>
                    <p className="mt-1 font-mono text-[11px] text-zinc-500">{launchedApp.packageName}</p>
                    {launchedFromVault && (
                      <div className="mt-2.5 rounded-lg border border-emerald-500/35 bg-emerald-500/10 px-2.5 py-1.5 text-[10px] leading-snug text-emerald-700 dark:text-emerald-300">
                        Launched from Hidden Vault
                        {state.os.hiddenVaultExcludeRecents
                          ? ' · FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS | FLAG_ACTIVITY_NEW_TASK'
                          : ''}
                      </div>
                    )}
                    <p className="mt-4 text-sm opacity-85">{launchedApp.summary}</p>
                    {state.os.appTimersMinutes[launchedApp.id] && (
                      <div className="mt-6 space-y-2 border-t border-zinc-500/20 pt-3 text-xs tabular-nums">
                        <div className="flex items-center justify-between">
                          <span className="inline-flex items-center gap-1"><Clock className="h-3.5 w-3.5" aria-hidden="true" /><span>Daily timer</span></span>
                          <span>{state.os.appMinutesUsedToday[launchedApp.id] ?? 0} / {state.os.appTimersMinutes[launchedApp.id]} min</span>
                        </div>
                        {(state.os.appMinutesUsedToday[launchedApp.id] ?? 0) >= state.os.appTimersMinutes[launchedApp.id] && !timerSnoozedIds.includes(launchedApp.id) && (
                          <div className="rounded-xl border border-amber-500/40 bg-amber-500/10 p-3 text-[11px]">
                            <div className="font-semibold text-amber-400">Mindful break · Daily limit reached</div>
                            <div className="mt-2 flex gap-2">
                              <button type="button" onClick={() => setTimerSnoozedIds((p) => [...p, launchedApp.id])} className="rounded-lg border border-amber-500/50 px-2.5 py-1 text-[10px]">Extend 5 min</button>
                              <button type="button" onClick={() => { setLaunchedApp(null); setLaunchedFromVault(false); }} className="rounded-lg bg-zinc-900 px-2.5 py-1 text-[10px] text-white dark:bg-zinc-100 dark:text-zinc-900">Close app</button>
                            </div>
                          </div>
                        )}
                      </div>
                    )}
                  </>
                ) : launchedShortcut ? (
                  <>
                    <div className="flex h-12 w-12 items-center justify-center rounded-2xl" style={{ backgroundColor: accentSoft, color: accentColor }}><Settings className="h-6 w-6" aria-hidden="true" /></div>
                    <h3 className="mt-4 font-display text-2xl font-semibold">{launchedShortcut.title}</h3>
                    <p className="mt-1 font-mono text-[11px] text-zinc-500">{launchedShortcut.intentAction}</p>
                    <p className="mt-4 text-sm opacity-85">{launchedShortcut.subtitle}.</p>
                  </>
                ) : null}
              </div>
              <button
                type="button"
                onClick={() => {
                  const wasVault = launchedFromVault;
                  setLaunchedApp(null);
                  setLaunchedShortcut(null);
                  setLaunchedFromVault(false);
                  if (wasVault && state.os.relockVaultOnExit) {
                    setHiddenUnlocked(false);
                    onScreenChange('home');
                    onNotify('Vault re-locked on exit');
                  }
                }}
                className="flex h-11 w-full items-center justify-center gap-2 rounded-xl text-xs font-medium"
                style={{ backgroundColor: accentColor, color: onAccent }}
              >
                <ArrowLeft className="h-4 w-4" aria-hidden="true" />
                <span>Return to GridLaunch</span>
              </button>
            </div>
          )}

          {/* SPLIT PULL-DOWN NOTIFICATION CENTER & CONTROL PANEL */}
          {activeSplitPanel && (
            <SplitPanelsOverlay
              activePanel={activeSplitPanel}
              initialEditMode={controlPanelStartInEdit}
              onSwitchPanel={(panel) => {
                if (panel !== 'controls') setControlPanelStartInEdit(false);
                setActiveSplitPanel(panel);
              }}
              state={state}
              isDark={isDark}
              accentColor={accentColor}
              onAccent={onAccent}
              timeString={timeString}
              dateString={dateString}
              notifications={SAMPLE_NOTIFICATIONS}
              appById={appById}
              getAppLabel={getAppLabel}
              onOpenApp={requestAppOpen}
              onThemeChange={onThemeChange}
              onDismissNotification={(appId) => {
                onUpdateOs({
                  dismissedNotificationAppIds: Array.from(
                    new Set([...state.os.dismissedNotificationAppIds, appId])
                  ),
                });
                onNotify('Dismissed notification');
              }}
              onClearAllNotifications={() => {
                onUpdateOs({
                  dismissedNotificationAppIds: SAMPLE_NOTIFICATIONS.map((n) => n.appId),
                });
                onNotify('Cleared all notifications');
              }}
              onUpdateOs={onUpdateOs}
              onOpenSettings={() => {
                setControlPanelStartInEdit(false);
                onScreenChange('settings');
              }}
              onClose={() => {
                setControlPanelStartInEdit(false);
                setActiveSplitPanel(null);
              }}
              onNotify={onNotify}
            />
          )}

          {/* OVERLAYS */}
          {homeMenuOpen && (
            <HomeMenuSheet
              isDark={isDark}
              isDefaultLauncher={state.isDefaultLauncher}
              accentColor={accentColor}
              onAccent={onAccent}
              onClose={() => setHomeMenuOpen(false)}
              onOpenWallpaper={() => { setHomeMenuOpen(false); setWallpaperPickerOpen(true); }}
              onOpenWidgets={() => { setHomeMenuOpen(false); setWidgetPickerOpen(true); }}
              onOpenSettings={() => { setHomeMenuOpen(false); onScreenChange('settings'); }}
              onOpenDefaultChooser={() => { setHomeMenuOpen(false); onOpenDefaultChooser(); }}
            />
          )}

          {wallpaperPickerOpen && (
            <WallpaperPickerSheet
              activeWallpaperId={state.wallpaperId}
              activeLockWallpaperId={state.os.lockWallpaperId}
              customWallpaperSrc={state.os.customWallpaperSrc}
              customLockWallpaperSrc={state.os.customLockWallpaperSrc}
              isDark={isDark}
              accentColor={accentColor}
              onAccent={onAccent}
              onSelectPreset={(id, target: WallpaperTarget) => {
                if (target === 'home' || target === 'both') onWallpaperChange(id);
                if (target === 'lock' || target === 'both') onUpdateOs({ lockWallpaperId: id });
                onNotify(
                  target === 'home'
                    ? 'Home wallpaper applied (FLAG_SYSTEM)'
                    : target === 'lock'
                    ? 'Lock screen wallpaper applied (FLAG_LOCK)'
                    : 'Home & Lock wallpaper applied (FLAG_SYSTEM | FLAG_LOCK)'
                );
              }}
              onUploadCustom={(url, target: WallpaperTarget) => {
                if (target === 'home') onUpdateOs({ customWallpaperSrc: url });
                else if (target === 'lock') onUpdateOs({ customLockWallpaperSrc: url });
                else onUpdateOs({ customWallpaperSrc: url, customLockWallpaperSrc: url });
                onNotify(
                  target === 'both'
                    ? 'Custom photo applied to Home & Lock'
                    : target === 'lock'
                    ? 'Custom photo applied to Lock Screen'
                    : 'Custom photo applied to Home Screen'
                );
              }}
              onClearCustom={(target: WallpaperTarget) => {
                if (target === 'home') onUpdateOs({ customWallpaperSrc: null });
                else if (target === 'lock') onUpdateOs({ customLockWallpaperSrc: null });
                else onUpdateOs({ customWallpaperSrc: null, customLockWallpaperSrc: null });
              }}
              onClose={() => setWallpaperPickerOpen(false)}
            />
          )}

          {widgetPickerOpen && (
            <WidgetPickerSheet
              isDark={isDark}
              accentColor={accentColor}
              onAddWidget={onAddWidget}
              onClose={() => setWidgetPickerOpen(false)}
            />
          )}

          {appInfoApp && (
            <AppInfoView
              app={appInfoApp}
              displayLabel={getAppLabel(appInfoApp)}
              state={state}
              isDark={isDark}
              accentColor={accentColor}
              onBack={() => setAppInfoAppId(null)}
              onRequestUninstall={() => { setUninstallAppId(appInfoApp.id); setAppInfoAppId(null); }}
              onNotify={onNotify}
            />
          )}

          {uninstallApp && (
            <UninstallConfirmDialog
              app={uninstallApp}
              displayLabel={getAppLabel(uninstallApp)}
              isDark={isDark}
              onCancel={() => setUninstallAppId(null)}
              onConfirm={() => {
                onUninstallApp(uninstallApp.id);
                setUninstallAppId(null);
              }}
            />
          )}

          {permissionsGuideOpen && (
            <PermissionsGuideModal
              state={state}
              isDark={isDark}
              accentColor={accentColor}
              onAccent={onAccent}
              onClose={() => setPermissionsGuideOpen(false)}
              onOpenDefaultChooser={onOpenDefaultChooser}
              onRequestAccessibility={() => { setPermissionsGuideOpen(false); onOpenAccessibilityDisclosure(); }}
              onToggleUsageAccess={() => onUpdateOs({ usageAccessGranted: !state.os.usageAccessGranted })}
              onToggleNotificationAccess={() => onUpdateOs({ notificationListenerEnabled: !state.os.notificationListenerEnabled })}
            />
          )}

          {showAccessibilityDisclosure && (
            <div className="absolute inset-0 z-50 flex items-center justify-center bg-black/70 p-4 backdrop-blur-sm">
              <div className={`animate-modal-in w-full max-w-[310px] rounded-3xl border p-5 shadow-2xl ${isDark ? 'border-zinc-800 bg-zinc-900 text-zinc-100' : 'border-zinc-200 bg-white text-zinc-900'}`}>
                <div className="flex items-start gap-2.5">
                  <Shield className="mt-0.5 h-5 w-5 shrink-0" style={{ color: accentColor }} aria-hidden="true" />
                  <div>
                    <h4 className="text-sm font-semibold">AccessibilityService disclosure</h4>
                    <p className="mt-2 text-xs leading-relaxed opacity-85">
                      Used strictly to perform <strong>Lock Screen</strong> on double-tap (no DeviceAdmin quirks). Never reads screen text, keystrokes, or personal data.
                    </p>
                  </div>
                </div>
                <div className="mt-4 flex gap-2">
                  <button type="button" onClick={onCloseAccessibilityDisclosure} className={`h-9 flex-1 rounded-xl border text-xs font-medium ${isDark ? 'border-zinc-700' : 'border-zinc-300'}`}>Decline</button>
                  <button type="button" onClick={onAcceptAccessibilityDisclosure} className="h-9 flex-1 rounded-xl text-xs font-medium" style={{ backgroundColor: accentColor, color: onAccent }}>Agree & enable</button>
                </div>
              </div>
            </div>
          )}

          {screenLockedOverlay && (
            <button type="button" onClick={() => onSetScreenLockedOverlay(false)} className="animate-modal-in absolute inset-0 z-50 flex flex-col items-center justify-center bg-black/95 text-center text-zinc-100">
              <Lock className="mb-3 h-7 w-7 opacity-75" aria-hidden="true" />
              <div className="font-display text-4xl font-semibold tabular-nums">{timeString.replace(/\s?(AM|PM)/i, '')}</div>
              <div className="mt-2 text-xs text-zinc-400">Locked via AccessibilityService global action</div>
              <div className="mt-6 text-[11px] text-zinc-500">Tap anywhere to wake preview</div>
            </button>
          )}

          {showDefaultChooser && (
            <div className="absolute inset-0 z-50 flex items-end bg-black/60 backdrop-blur-xs">
              <div className={`animate-sheet-in w-full rounded-t-3xl border-t p-5 ${isDark ? 'border-zinc-800 bg-zinc-900 text-zinc-100' : 'border-zinc-200 bg-white text-zinc-900'}`}>
                <h4 className="text-sm font-semibold">Default home app</h4>
                <p className="mt-1 font-mono text-[10px] text-zinc-500">ACTION_MAIN · CATEGORY_HOME</p>
                <p className="mt-2 text-xs opacity-85">Select GridLaunch as your system home launcher. Zero DeviceAdmin calls.</p>
                <div className="mt-4 flex gap-2">
                  <button type="button" onClick={onCloseDefaultChooser} className={`h-10 flex-1 rounded-xl border text-xs font-medium ${isDark ? 'border-zinc-700' : 'border-zinc-300'}`}>Cancel</button>
                  <button type="button" onClick={() => { onConfirmDefaultLauncher(); onCloseDefaultChooser(); }} className="h-10 flex-1 rounded-xl text-xs font-medium" style={{ backgroundColor: accentColor, color: onAccent }}>Set as default</button>
                </div>
              </div>
            </div>
          )}

          {lockPrompt && (
            <CustomPinLockView
              title={lockPrompt.reason}
              pinValue={pinInput}
              pinError={pinError}
              biometricEnabled={state.pinLock.biometricEnabled}
              biometricBusy={biometricBusy}
              isDark={isDark}
              defaultAccent={accentColor}
              defaultOnAccent={onAccent}
              lockWallpaperId={state.os.lockWallpaperId}
              customLockWallpaperSrc={state.os.customLockWallpaperSrc}
              styleConfig={state.os.lockScreenStyle}
              lowEndPerformanceMode={isLowEndMode}
              timeString={timeString}
              dateString={dateString}
              onDigit={handlePinDigit}
              onBackspace={handlePinBackspace}
              onBiometric={handleBiometricVerify}
              onCancel={() => {
                setLockPrompt(null);
                setPinInput('');
                setPinError('');
              }}
            />
          )}

          {/* Bottom Gesture Pill or 3-Button Navigation Bar */}
          <div
            className="relative z-20 flex shrink-0 items-center justify-between px-5"
            style={{
              height: `${38 + state.os.gestureBarPadding}px`,
              paddingBottom: `${state.os.gestureBarPadding}px`,
              backgroundColor:
                screen === 'home'
                  ? 'transparent'
                  : state.theme === 'amoled'
                  ? '#000000'
                  : isDark
                  ? 'rgba(18,19,22,0.95)'
                  : 'rgba(247,246,243,0.96)',
            }}
          >
            {state.os.navBarMode === 'buttons' ? (
              <div className={`flex w-full items-center justify-around ${screen === 'home' ? homeTextClass : isDark ? 'text-zinc-200' : 'text-zinc-800'}`}>
                <button type="button" aria-label="Back" onClick={() => { if (homeMenuOpen) setHomeMenuOpen(false); else if (activeSplitPanel) setActiveSplitPanel(null); else if (launchedApp || launchedShortcut) { setLaunchedApp(null); setLaunchedShortcut(null); } else if (screen !== 'home') onScreenChange('home'); }} className="flex h-8 w-12 items-center justify-center rounded-lg hover:bg-white/10">
                  <ArrowLeft className="h-4 w-4" aria-hidden="true" />
                </button>
                <button
                  type="button"
                  aria-label="Home"
                  onClick={() => {
                    setLaunchedApp(null);
                    setLaunchedShortcut(null);
                    setHomeMenuOpen(false);
                    setActiveSplitPanel(null);
                    if (screen === 'home') {
                      if (state.os.homeButtonAction === 'search') onScreenChange('search');
                      else if (state.os.homeButtonAction === 'drawer') onScreenChange('drawer');
                    } else {
                      onScreenChange('home');
                    }
                  }}
                  className="flex h-8 w-12 items-center justify-center rounded-lg hover:bg-white/10"
                >
                  <Circle className="h-3.5 w-3.5" aria-hidden="true" />
                </button>
                <button type="button" aria-label="Drawer" onClick={() => onScreenChange(screen === 'drawer' ? 'home' : 'drawer')} className="flex h-8 w-12 items-center justify-center rounded-lg hover:bg-white/10">
                  <Square className="h-3 w-3" aria-hidden="true" />
                </button>
              </div>
            ) : (
              <>
                <button type="button" onClick={() => onScreenChange('feed')} className={`inline-flex items-center gap-1 rounded-md px-1.5 py-1 text-[11px] font-medium ${screen === 'feed' ? 'opacity-100' : 'opacity-65 hover:opacity-100'} ${screen === 'home' ? homeTextClass : isDark ? 'text-zinc-200' : 'text-zinc-800'}`}>
                  {state.os.notificationListenerEnabled && <Bell className="h-3 w-3" aria-hidden="true" />}
                  <span>Feed</span>
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setLaunchedApp(null);
                    setLaunchedShortcut(null);
                    setHomeMenuOpen(false);
                    setActiveSplitPanel(null);
                    if (screen === 'home') {
                      if (state.os.homeButtonAction === 'search') onScreenChange('search');
                      else if (state.os.homeButtonAction === 'drawer') onScreenChange('drawer');
                    } else {
                      onScreenChange('home');
                    }
                  }}
                  aria-label="Home screen"
                  className="flex h-7 w-16 items-center justify-center"
                >
                  <span className={`block h-1 w-12 rounded-full ${screen === 'home' ? (wallpaper.isDarkWallpaper || state.theme === 'amoled' || state.os.textOnlyMode ? 'bg-white/85' : 'bg-zinc-900/75') : isDark ? 'bg-zinc-400' : 'bg-zinc-500'}`} />
                </button>
                <div className="flex items-center gap-2">
                  <button type="button" onClick={() => onScreenChange('drawer')} className={`rounded-md px-1.5 py-1 text-[11px] font-medium ${screen === 'drawer' ? 'opacity-100' : 'opacity-65 hover:opacity-100'} ${screen === 'home' ? homeTextClass : isDark ? 'text-zinc-200' : 'text-zinc-800'}`}>Drawer</button>
                  <button type="button" onClick={() => onScreenChange('search')} className={`rounded-md px-1.5 py-1 text-[11px] font-medium ${screen === 'search' ? 'opacity-100' : 'opacity-65 hover:opacity-100'} ${screen === 'home' ? homeTextClass : isDark ? 'text-zinc-200' : 'text-zinc-800'}`}>Search</button>
                </div>
              </>
            )}
          </div>
        </div>
      </div>

      <div className="text-xs tabular-nums text-zinc-500 dark:text-zinc-400">
        {frame.label} · {effectiveColumns}×{state.grid.rows} grid · Drag icons to reorder · Hold empty space for menu
      </div>
    </div>
  );
}

interface DrawerAppTileProps {
  app: AppEntry;
  label: string;
  state: LauncherState;
  iconPackId: IconPackId;
  shape: IconShape;
  badgeCount: number;
  accentColor: string;
  isDark: boolean;
  metaHint?: string;
  onLongPress: () => void;
  onOpen: () => void;
  onMenu: () => void;
}

function DrawerAppTile({
  app,
  label,
  state,
  iconPackId,
  shape,
  badgeCount,
  accentColor,
  isDark,
  metaHint,
  onLongPress,
  onOpen,
  onMenu,
}: DrawerAppTileProps) {
  const timerRef = useRef<number | null>(null);
  const triggeredRef = useRef(false);

  return (
    <div className="group relative flex flex-col items-center">
      <button
        type="button"
        onPointerDown={() => {
          triggeredRef.current = false;
          timerRef.current = window.setTimeout(() => {
            triggeredRef.current = true;
            onLongPress();
          }, 420);
        }}
        onPointerUp={() => {
          if (timerRef.current !== null) window.clearTimeout(timerRef.current);
        }}
        onPointerLeave={() => {
          if (timerRef.current !== null) window.clearTimeout(timerRef.current);
        }}
        onClick={() => {
          if (triggeredRef.current) {
            triggeredRef.current = false;
            return;
          }
          onOpen();
        }}
        onContextMenu={(e) => {
          e.preventDefault();
          onMenu();
        }}
        className="touch-item flex w-full flex-col items-center gap-1 rounded-xl p-1"
      >
        <AppIconBadge
          app={app}
          theme={state.theme}
          shape={shape}
          iconPackId={iconPackId}
          materialYouAccent={accentColor}
          materialYouEnabled={state.materialYouEnabled}
          isLocked={state.lockedAppIds.includes(app.id) && state.pinLock.enabled}
          badgeCount={badgeCount}
        />
        <span className={`max-w-[68px] truncate text-[11px] font-medium ${isDark ? 'text-zinc-200' : 'text-zinc-800'}`}>{label}</span>
        {metaHint && <span className="truncate text-[9px] tabular-nums text-zinc-500">{metaHint}</span>}
      </button>
      <button
        type="button"
        onClick={onMenu}
        aria-label={`Actions for ${label}`}
        className="absolute right-0.5 top-0 flex h-5 w-5 items-center justify-center rounded-full bg-black/60 text-white opacity-0 transition-opacity group-hover:opacity-100 focus-visible:opacity-100"
      >
        <MoreHorizontal className="h-3 w-3" aria-hidden="true" />
      </button>
    </div>
  );
}
