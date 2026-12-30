export type ControlTileCategory =
  | 'Connectivity & Internet'
  | 'Hardware & Quick Controls'
  | 'Display & Battery'
  | 'Privacy & Utilities';

export type ControlTileId =
  | 'wifi'
  | 'mobile_data'
  | 'hotspot'
  | 'bluetooth'
  | 'airplane'
  | 'nearby_share'
  | 'internet_panel'
  | 'flashlight'
  | 'auto_rotate'
  | 'sound_mode'
  | 'dnd'
  | 'location'
  | 'battery_saver'
  | 'adaptive_brightness'
  | 'dark_theme'
  | 'night_light'
  | 'screen_timeout'
  | 'color_inversion'
  | 'camera_access'
  | 'mic_access'
  | 'screen_record'
  | 'alarm'
  | 'calculator'
  | 'launcher_settings';

export type TilePermissionKind = 'WRITE_SETTINGS' | 'NOTIFICATION_POLICY' | 'ACCESSIBILITY';

export interface ControlTileDefinition {
  id: ControlTileId;
  label: string;
  category: ControlTileCategory;
  iconName: string;
  /** Minimum Android API level where this tile is shown (29 = A10, 31 = A12+) */
  minApi: 29 | 31;
  /** True when third-party launchers open a native Settings.Panel / ACTION_* intent */
  restrictedFallback: boolean;
  /** Optional on-demand permission checked only when user taps this tile */
  requiredPermission?: TilePermissionKind;
  /** Intent or system API label shown in fallback toast */
  intentHint: string;
}

export const CONTROL_TILE_LIBRARY: ControlTileDefinition[] = [
  // Connectivity & Internet
  {
    id: 'wifi',
    label: 'Wi-Fi',
    category: 'Connectivity & Internet',
    iconName: 'Wifi',
    minApi: 29,
    restrictedFallback: true,
    intentHint: 'Settings.Panel.ACTION_INTERNET_CONNECTIVITY',
  },
  {
    id: 'mobile_data',
    label: 'Mobile Data',
    category: 'Connectivity & Internet',
    iconName: 'Signal',
    minApi: 29,
    restrictedFallback: true,
    intentHint: 'Settings.Panel.ACTION_INTERNET_CONNECTIVITY / ACTION_DATA_ROAMING_SETTINGS',
  },
  {
    id: 'hotspot',
    label: 'Hotspot',
    category: 'Connectivity & Internet',
    iconName: 'Radio',
    minApi: 29,
    restrictedFallback: true,
    intentHint: 'com.android.settings.TetherSettings / Settings.ACTION_WIRELESS_SETTINGS',
  },
  {
    id: 'bluetooth',
    label: 'Bluetooth',
    category: 'Connectivity & Internet',
    iconName: 'Bluetooth',
    minApi: 29,
    restrictedFallback: true,
    intentHint: 'Settings.ACTION_BLUETOOTH_SETTINGS',
  },
  {
    id: 'airplane',
    label: 'Airplane',
    category: 'Connectivity & Internet',
    iconName: 'Plane',
    minApi: 29,
    restrictedFallback: true,
    intentHint: 'Settings.ACTION_AIRPLANE_MODE_SETTINGS',
  },
  {
    id: 'nearby_share',
    label: 'Nearby Share',
    category: 'Connectivity & Internet',
    iconName: 'Share2',
    minApi: 29,
    restrictedFallback: true,
    intentHint: 'Nearby Share intent -> fallback Settings.ACTION_SETTINGS',
  },
  {
    id: 'internet_panel',
    label: 'Internet',
    category: 'Connectivity & Internet',
    iconName: 'Globe',
    minApi: 31,
    restrictedFallback: true,
    intentHint: 'Settings.Panel.ACTION_INTERNET_CONNECTIVITY (A12+)',
  },

  // Hardware & Quick Controls
  {
    id: 'flashlight',
    label: 'Flashlight',
    category: 'Hardware & Quick Controls',
    iconName: 'Flashlight',
    minApi: 29,
    restrictedFallback: false,
    intentHint: 'CameraManager.setTorchMode()',
  },
  {
    id: 'auto_rotate',
    label: 'Auto-rotate',
    category: 'Hardware & Quick Controls',
    iconName: 'RotateCw',
    minApi: 29,
    restrictedFallback: false,
    requiredPermission: 'WRITE_SETTINGS',
    intentHint: 'Settings.System.ACCELEROMETER_ROTATION',
  },
  {
    id: 'sound_mode',
    label: 'Sound',
    category: 'Hardware & Quick Controls',
    iconName: 'Volume2',
    minApi: 29,
    restrictedFallback: false,
    requiredPermission: 'NOTIFICATION_POLICY',
    intentHint: 'AudioManager.ringerMode (NORMAL / VIBRATE / SILENT)',
  },
  {
    id: 'dnd',
    label: 'Do Not Disturb',
    category: 'Hardware & Quick Controls',
    iconName: 'Moon',
    minApi: 29,
    restrictedFallback: false,
    requiredPermission: 'NOTIFICATION_POLICY',
    intentHint: 'NotificationManager.setInterruptionFilter()',
  },
  {
    id: 'location',
    label: 'Location',
    category: 'Hardware & Quick Controls',
    iconName: 'MapPin',
    minApi: 29,
    restrictedFallback: true,
    intentHint: 'Settings.ACTION_LOCATION_SOURCE_SETTINGS',
  },

  // Display & Battery
  {
    id: 'battery_saver',
    label: 'Battery Saver',
    category: 'Display & Battery',
    iconName: 'BatteryCharging',
    minApi: 29,
    restrictedFallback: true,
    intentHint: 'Settings.ACTION_BATTERY_SAVER_SETTINGS',
  },
  {
    id: 'adaptive_brightness',
    label: 'Auto Bright',
    category: 'Display & Battery',
    iconName: 'SunMedium',
    minApi: 29,
    restrictedFallback: false,
    requiredPermission: 'WRITE_SETTINGS',
    intentHint: 'Settings.System.SCREEN_BRIGHTNESS_MODE',
  },
  {
    id: 'dark_theme',
    label: 'Dark Theme',
    category: 'Display & Battery',
    iconName: 'Contrast',
    minApi: 29,
    restrictedFallback: true,
    intentHint: 'Settings.ACTION_DISPLAY_SETTINGS (launcher theme synced)',
  },
  {
    id: 'night_light',
    label: 'Night Light',
    category: 'Display & Battery',
    iconName: 'Sunset',
    minApi: 29,
    restrictedFallback: true,
    intentHint: 'Settings.ACTION_NIGHT_DISPLAY_SETTINGS',
  },
  {
    id: 'screen_timeout',
    label: 'Timeout',
    category: 'Display & Battery',
    iconName: 'Timer',
    minApi: 29,
    restrictedFallback: false,
    requiredPermission: 'WRITE_SETTINGS',
    intentHint: 'Settings.System.SCREEN_OFF_TIMEOUT (15s–5m)',
  },
  {
    id: 'color_inversion',
    label: 'Invert Color',
    category: 'Display & Battery',
    iconName: 'Eye',
    minApi: 29,
    restrictedFallback: true,
    intentHint: 'Settings.ACTION_ACCESSIBILITY_SETTINGS',
  },

  // Privacy & Utilities (Android 12+ compatible)
  {
    id: 'camera_access',
    label: 'Camera Access',
    category: 'Privacy & Utilities',
    iconName: 'Camera',
    minApi: 31,
    restrictedFallback: true,
    intentHint: 'Settings.ACTION_PRIVACY_SETTINGS (API 31+)',
  },
  {
    id: 'mic_access',
    label: 'Mic Access',
    category: 'Privacy & Utilities',
    iconName: 'Mic',
    minApi: 31,
    restrictedFallback: true,
    intentHint: 'Settings.ACTION_PRIVACY_SETTINGS (API 31+)',
  },
  {
    id: 'screen_record',
    label: 'Screenshot',
    category: 'Privacy & Utilities',
    iconName: 'Camera',
    minApi: 29,
    restrictedFallback: false,
    requiredPermission: 'ACCESSIBILITY',
    intentHint: 'GLOBAL_ACTION_TAKE_SCREENSHOT (Android 9+)',
  },
  {
    id: 'alarm',
    label: 'Alarm',
    category: 'Privacy & Utilities',
    iconName: 'AlarmClock',
    minApi: 29,
    restrictedFallback: false,
    intentHint: 'AlarmClock.ACTION_SHOW_ALARMS',
  },
  {
    id: 'calculator',
    label: 'Calculator',
    category: 'Privacy & Utilities',
    iconName: 'Calculator',
    minApi: 29,
    restrictedFallback: false,
    intentHint: 'Intent.CATEGORY_APP_CALCULATOR',
  },
  {
    id: 'launcher_settings',
    label: 'Settings',
    category: 'Privacy & Utilities',
    iconName: 'Settings',
    minApi: 29,
    restrictedFallback: false,
    intentHint: 'GridLaunch Launcher Settings',
  },
];

export const DEFAULT_CONTROL_TILE_ORDER: ControlTileId[] = CONTROL_TILE_LIBRARY.map((t) => t.id);

export const DEFAULT_CONTROL_TILE_HIDDEN: ControlTileId[] = [
  'nearby_share',
  'hotspot',
  'screen_timeout',
  'color_inversion',
  'screen_record',
  'adaptive_brightness',
  'dnd',
  'night_light',
  'alarm',
  'calculator',
  'camera_access',
  'mic_access',
];
