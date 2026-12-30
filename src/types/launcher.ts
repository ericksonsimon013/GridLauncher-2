export type ThemeMode = 'dark' | 'light' | 'amoled';

export type DeviceFormFactor = 'phone' | 'landscape' | 'foldable' | 'tablet';

export type AppCategory =
  | 'Communication'
  | 'Media'
  | 'Productivity'
  | 'Tools'
  | 'Finance'
  | 'Reading'
  | 'Creative'
  | 'System';

export type DrawerSortMode = 'alpha' | 'recent' | 'usage';

export type StudioTab = 'launcher' | 'os' | 'search' | 'security' | 'kotlin' | 'about';

export type LauncherScreen = 'feed' | 'home' | 'drawer' | 'search' | 'hidden' | 'settings';

export type IconShape = 'squircle' | 'rounded' | 'circle' | 'teardrop' | 'hexagon';

export type IconSizeMode = 'sm' | 'md' | 'lg';

export type IconPackId = 'native' | 'mono-line' | 'ceramic' | 'outline-studio';

export type LeftScreenMode = 'off' | 'rss' | 'suggestions';

export type FocusModeId = 'off' | 'deep-work' | 'evening';

export type SwipeActionType = 'open-settings' | 'toggle-lock' | 'open-folder-hint' | 'launch-notes' | 'none';

export type WidgetSourceKind = 'glance-clock' | 'glance-calendar' | 'glance-media' | 'third-party';

export interface WidgetInstance {
  id: string;
  title: string;
  subtitle: string;
  providerComponent: string;
  kind: WidgetSourceKind;
  colSpan: number; // 1..4
  rowSpan: number; // 1..3
  zIndex: number;
  stackGroupId?: string;
  isThirdParty: boolean;
  /** User must explicitly configure weather/location before weather line renders */
  weatherLocation?: string;
}

export interface NotificationBadgeItem {
  appId: string;
  count: number;
  previewText: string;
  isSensitiveOtp?: boolean;
  receivedAtLabel: string;
}

export interface RssFeedItem {
  id: string;
  source: string;
  title: string;
  summary: string;
  publishedLabel: string;
  category: string;
}

export interface IconPackPreset {
  id: IconPackId;
  name: string;
  vendor: string;
  description: string;
  strokeWidth: number;
  styleVariant: 'filled' | 'mono' | 'outline' | 'ceramic';
}

export interface AssetPackItem {
  id: string;
  name: string;
  path: string;
  category: 'Wallpapers' | 'Icon Packs' | 'Theme Atlases' | 'Fonts (OFL)' | 'Local Guides';
  sizeMb: number;
  license: string;
  required: boolean;
  description: string;
}

export interface AppEntry {
  id: string;
  label: string;
  packageName: string;
  category: AppCategory;
  iconName: string;
  toneLight: string;
  toneDark: string;
  isSystem?: boolean;
  isBloatwareCandidate?: boolean;
  defaultHomeSlot?: number;
  defaultDockSlot?: number;
  initialUsageCount: number;
  initialLastUsedMinutesAgo: number;
  summary: string;
}

export interface CustomFolder {
  id: string;
  name: string;
  appIds: string[];
}

export interface WallpaperPreset {
  id: string;
  name: string;
  subtitle: string;
  src: string | null; // null = pure pitch-black AMOLED canvas
  isDarkWallpaper: boolean;
  palette: {
    label: string;
    accentDark: string;
    accentLight: string;
    accentStrongDark: string;
    accentStrongLight: string;
    accentSoftDark: string;
    accentSoftLight: string;
    onAccentDark: string;
    onAccentLight: string;
    surfaceDark: string;
    surfaceLight: string;
    dockDark: string;
    dockLight: string;
    /** Simulated Android 12+ color resource names */
    systemAccent1Ref: string;
    systemAccent2Ref: string;
    systemNeutral1Ref: string;
  };
}

export interface SettingsShortcut {
  id: string;
  title: string;
  subtitle: string;
  intentAction: string;
  iconName: string;
}

export interface LocalFileItem {
  id: string;
  name: string;
  path: string;
  sizeLabel: string;
  modifiedLabel: string;
  kind: 'document' | 'image' | 'audio' | 'archive';
}

export interface ContactPreview {
  id: string;
  name: string;
  phone: string;
  group: string;
}

export interface PinLockConfig {
  enabled: boolean;
  saltHex: string;
  hashHex: string;
  biometricEnabled: boolean;
  lockHiddenDrawer: boolean;
}

export type FontChoice = 'dm-sans' | 'plus-jakarta' | 'system' | 'jetbrains-mono';
export type FontScaleMode = 'compact' | 'default' | 'large';
export type NavBarMode = 'gesture' | 'buttons';
export type SearchBarPosition = 'bottom' | 'top';
export type DrawerStyleMode = 'vertical' | 'horizontal' | 'tabs';
export type BadgeStyleMode = 'numeric' | 'dot' | 'tinted';
export type HomeButtonAction = 'nothing' | 'search' | 'drawer';
export type AnimationSpeedMode = 'normal' | 'fast' | 'off';
export type LabelColorMode = 'auto' | 'white' | 'dark' | 'accent';
export type IconSwipeAction = 'none' | 'app-info' | 'open-folder' | 'quick-search';
export type WallpaperTarget = 'home' | 'lock' | 'both';
export type LockBgStyle = 'scrim' | 'wallpaper' | 'amoled' | 'blur';
export type LockAccentPreset = 'auto' | 'emerald' | 'amber' | 'slate' | 'rose';
export type LockKeypadStyle = 'circle' | 'grid' | 'minimal';
export type LockBiometricLayout = 'inline' | 'pill' | 'hidden';

export interface LockScreenStyleConfig {
  bgStyle: LockBgStyle;
  accentPreset: LockAccentPreset;
  keypadStyle: LockKeypadStyle;
  showClock: boolean;
  greetingText: string;
  biometricLayout: LockBiometricLayout;
}

export interface HomeItemPosition {
  pageIndex: number;
  row: number;
  col: number;
}

export interface GridConfig {
  columns: number;
  rows: number;
  dockSize: number;
  showLabels: boolean;
  showDockLabels: boolean;
  iconShape: IconShape;
  iconSize: IconSizeMode;
  iconPadding: number;
  subgridEnabled: boolean;
  iconNormalization: boolean;
  labelSize: 'sm' | 'md' | 'lg';
  labelColorMode: LabelColorMode;
  labelShadow: boolean;
  labelSingleLine: boolean;
  fontFamily: FontChoice;
  fontScale: FontScaleMode;
}

export interface PerAppIconOverride {
  iconPackId?: IconPackId;
  shape?: IconShape;
}

export interface OsIntegrationConfig {
  accessibilityLockEnabled: boolean;
  accessibilityDisclosureAccepted: boolean;
  notificationListenerEnabled: boolean;
  otpRedactionEnabled: boolean;
  leftScreenMode: LeftScreenMode;
  swipeUpAction: SwipeActionType;
  hotkeysEnabled: boolean;
  textOnlyMode: boolean;
  focusMode: FocusModeId;
  focusAllowedAppIds: string[];
  appTimersMinutes: Record<string, number>;
  appMinutesUsedToday: Record<string, number>;
  weatherCity: string;
  iconPackId: IconPackId;
  perAppIconOverrides: Record<string, PerAppIconOverride>;
  enabledAssetPackIds: string[];
  mediaPlaying: boolean;
  mediaTrackIndex: number;
  navBarMode: NavBarMode;
  searchBarPosition: SearchBarPosition;
  reducedMotion: boolean;
  dismissedNotificationAppIds: string[];
  sentInlineReplies: Record<string, string>;
  swipeUpDrawerEnabled: boolean;
  usageAccessGranted: boolean;
  uninstallPermissionGranted: boolean;
  customWallpaperSrc: string | null;
  // Upgraded 6-section settings
  dockVisible: boolean;
  dockScrollablePages: boolean;
  dockOpacity: number;
  wallpaperParallax: boolean;
  lockLayout: boolean;
  infinitePageLoop: boolean;
  showStatusBar: boolean;
  forceDarkStatusIcons: boolean;
  gestureBarPadding: number;
  drawerStyle: DrawerStyleMode;
  drawerOpacity: number;
  pinFavoritesTop: boolean;
  autoOpenKeyboardWithDrawer: boolean;
  searchAppsEnabled: boolean;
  searchFilesEnabled: boolean;
  searchWebShortcutsEnabled: boolean;
  themeAutoSchedule: boolean;
  allowWidget1x1: boolean;
  allowWidgetOverlap: boolean;
  badgeStyle: BadgeStyleMode;
  swipeDownNotifications: boolean;
  pinchOverviewEnabled: boolean;
  iconSwipeUpAction: IconSwipeAction;
  iconSwipeDownAction: IconSwipeAction;
  homeButtonAction: HomeButtonAction;
  cloudSafBackupEnabled: boolean;
  animationSpeed: AnimationSpeedMode;
  relockVaultOnExit: boolean;
  hiddenVaultExcludeRecents: boolean;
  // Low-RAM / Nokia 2.4 optimization settings
  lowEndPerformanceMode: boolean;
  useRealtimeBlur: boolean;
  simulatedApiLevel: 29 | 30 | 31 | 35;
  // Safe Android-compliant lock-screen customization (no SYSTEM_ALERT_WINDOW / no Keyguard override)
  lockWallpaperId: string;
  customLockWallpaperSrc: string | null;
  lockScreenStyle: LockScreenStyleConfig;
  // Split pull-down Notification Center & Control Panel (in-window only, zero SYSTEM_ALERT_WINDOW)
  splitPanelRatio: number; // 25..75 (% width for left Notification panel vs right Control panel)
  topSwipeZonePercent: 15 | 25 | 35; // Top vertical zone % that triggers split pull-down (default 25 = top quarter)
  fallbackToSystemShade: boolean;
  writeSettingsGranted: boolean;
  notificationPolicyGranted: boolean;
  controlPanelTileOrder: string[];
  controlPanelHiddenTileIds: string[];
}

export interface AcceptanceChecks {
  apkSizeChecked: boolean;
  defaultLauncherChecked: boolean;
  widgetsChecked: boolean;
  searchGesturesChecked: boolean;
  backupRestoreChecked: boolean;
  forceCloseChecked: boolean;
}

export interface LauncherState {
  schemaVersion: number;
  theme: ThemeMode;
  wallpaperId: string;
  materialYouEnabled: boolean;
  grid: GridConfig;
  isDefaultLauncher: boolean;
  drawerSort: DrawerSortMode;
  groupByCategory: boolean;
  contactsPermissionGranted: boolean;
  hideBloatware: boolean;
  homeAppIds: string[];
  homePageCount: number;
  homeItemPositions: Record<string, HomeItemPosition>;
  dockAppIds: string[];
  folders: CustomFolder[];
  widgets: WidgetInstance[];
  hiddenAppIds: string[];
  uninstalledAppIds: string[];
  bloatwareAppIds: string[];
  lockedAppIds: string[];
  labelOverrides: Record<string, string>;
  usageCounts: Record<string, number>;
  lastUsedTimestamps: Record<string, number>;
  pinLock: PinLockConfig;
  os: OsIntegrationConfig;
  checks: AcceptanceChecks;
  lastSavedAt: string;
}

export interface BackupPayload {
  app: 'GridLaunch';
  vendor: 'Teelee Interactives';
  schemaVersion: number;
  exportedAt: string;
  widgetRebindNote: string;
  config: {
    theme: ThemeMode;
    wallpaperId: string;
    materialYouEnabled: boolean;
    grid: GridConfig;
    drawerSort: DrawerSortMode;
    groupByCategory: boolean;
    hideBloatware: boolean;
    homeAppIds: string[];
    dockAppIds: string[];
    folders: CustomFolder[];
    widgets: WidgetInstance[];
    hiddenAppIds: string[];
    bloatwareAppIds: string[];
    lockedAppIds: string[];
    labelOverrides: Record<string, string>;
    os: Omit<OsIntegrationConfig, 'accessibilityDisclosureAccepted'>;
  };
}
