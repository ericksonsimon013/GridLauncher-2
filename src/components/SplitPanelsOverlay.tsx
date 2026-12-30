import { useEffect, useMemo, useRef, useState } from 'react';
import {
  AlarmClock,
  ArrowDown,
  ArrowUp,
  BatteryCharging,
  BatteryFull,
  Bell,
  Bluetooth,
  Calculator,
  Camera,
  Check,
  Contrast,
  Eye,
  Flashlight,
  Globe,
  GripVertical,
  MapPin,
  Mic,
  Minus,
  Moon,
  Pause,
  Pencil,
  Plane,
  Play,
  Plus,
  Radio,
  RotateCcw,
  RotateCw,
  Settings,
  Share2,
  Signal,
  SkipBack,
  SkipForward,
  SlidersHorizontal,
  Sun,
  SunMedium,
  Sunset,
  Timer,
  Video,
  Volume2,
  VolumeX,
  Wifi,
  X,
} from 'lucide-react';
import type {
  AppEntry,
  LauncherState,
  NotificationBadgeItem,
  ThemeMode,
} from '../types/launcher';
import { OFFLINE_MEDIA_TRACKS } from '../data/catalog';
import {
  CONTROL_TILE_LIBRARY,
  DEFAULT_CONTROL_TILE_HIDDEN,
  DEFAULT_CONTROL_TILE_ORDER,
  type ControlTileDefinition,
  type ControlTileId,
} from '../data/controlTiles';
import { AppIconBadge } from './AppIconGlyph';

export type ActiveSplitPanel = 'notifications' | 'controls';

interface SplitPanelsOverlayProps {
  activePanel: ActiveSplitPanel;
  initialEditMode?: boolean;
  onSwitchPanel: (panel: ActiveSplitPanel) => void;
  state: LauncherState;
  isDark: boolean;
  accentColor: string;
  onAccent: string;
  timeString: string;
  dateString: string;
  notifications: NotificationBadgeItem[];
  appById: Map<string, AppEntry>;
  getAppLabel: (app: AppEntry) => string;
  onOpenApp: (app: AppEntry) => void;
  onThemeChange: (theme: ThemeMode) => void;
  onDismissNotification: (appId: string) => void;
  onClearAllNotifications: () => void;
  onUpdateOs: (patch: Partial<LauncherState['os']>) => void;
  onOpenSettings: () => void;
  onClose: () => void;
  onNotify: (msg: string) => void;
}

type RingerMode = 'sound' | 'vibrate' | 'silent';

const TILE_ICON_MAP: Record<string, typeof Wifi> = {
  Wifi,
  Signal,
  Radio,
  Bluetooth,
  Plane,
  Share2,
  Globe,
  Flashlight,
  RotateCw,
  Volume2,
  Moon,
  MapPin,
  BatteryCharging,
  SunMedium,
  Contrast,
  Sunset,
  Timer,
  Eye,
  Camera,
  Mic,
  Video,
  AlarmClock,
  Calculator,
  Settings,
};

const TIMEOUT_OPTIONS = ['15s', '30s', '1m', '2m', '5m'];

interface TilePermPrompt {
  kind: 'WRITE_SETTINGS' | 'NOTIFICATION_POLICY' | 'ACCESSIBILITY';
  title: string;
  body: string;
  intentName: string;
  grantLabel: string;
}

const TILE_DEF_MAP = new Map<string, ControlTileDefinition>(
  CONTROL_TILE_LIBRARY.map((tile) => [tile.id, tile])
);

export function SplitPanelsOverlay({
  activePanel,
  initialEditMode = false,
  onSwitchPanel,
  state,
  isDark,
  accentColor,
  onAccent,
  timeString,
  dateString,
  notifications,
  appById,
  getAppLabel,
  onOpenApp,
  onThemeChange,
  onDismissNotification,
  onClearAllNotifications,
  onUpdateOs,
  onOpenSettings,
  onClose,
  onNotify,
}: SplitPanelsOverlayProps) {
  // Smooth swipe-up to spring closed
  const dragStartY = useRef<number | null>(null);
  const [dragY, setDragY] = useState(0);
  const [isDraggingClose, setIsDraggingClose] = useState(false);

  // Notification card horizontal swipe-to-dismiss state
  const cardDragRef = useRef<{ id: string; startX: number } | null>(null);
  const [cardDragX, setCardDragX] = useState<Record<string, number>>({});

  // Control Panel Edit Mode
  const [editMode, setEditMode] = useState(initialEditMode && activePanel === 'controls');
  const [draggingTileId, setDraggingTileId] = useState<string | null>(null);
  const [dragOverTileId, setDragOverTileId] = useState<string | null>(null);

  useEffect(() => {
    if (initialEditMode && activePanel === 'controls') {
      setEditMode(true);
    }
  }, [initialEditMode, activePanel]);

  useEffect(() => {
    if (activePanel !== 'controls' && editMode) {
      setEditMode(false);
    }
  }, [activePanel, editMode]);

  // Local Control Panel hardware states (lightweight, zero background services)
  const [brightness, setBrightness] = useState(72);
  const [mediaVolume, setMediaVolume] = useState(65);
  const [ringVolume, setRingVolume] = useState(50);
  const [torchOn, setTorchOn] = useState(false);
  const [autoRotate, setAutoRotate] = useState(false);
  const [ringer, setRinger] = useState<RingerMode>('sound');
  const [wifiOn, setWifiOn] = useState(true);
  const [btOn, setBtOn] = useState(false);
  const [dataOn, setDataOn] = useState(true);
  const [hotspotOn, setHotspotOn] = useState(false);
  const [airplaneOn, setAirplaneOn] = useState(false);
  const [nearbyShareOn, setNearbyShareOn] = useState(false);
  const [dndOn, setDndOn] = useState(false);
  const [locationOn, setLocationOn] = useState(false);
  const [batterySaverOn, setBatterySaverOn] = useState(false);
  const [adaptiveBrightnessOn, setAdaptiveBrightnessOn] = useState(true);
  const [nightLightOn, setNightLightOn] = useState(false);
  const [timeoutIndex, setTimeoutIndex] = useState(1);
  const [invertColorOn, setInvertColorOn] = useState(false);
  const [cameraAccessOn, setCameraAccessOn] = useState(true);
  const [micAccessOn, setMicAccessOn] = useState(true);
  const [recordingOn, setRecordingOn] = useState(false);

  // In-app disclosures (prompted strictly on-demand when a tile requires it)
  const [notifDisclosureOpen, setNotifDisclosureOpen] = useState(false);
  const [permPrompt, setPermPrompt] = useState<TilePermPrompt | null>(null);
  const [lastSyncedAt, setLastSyncedAt] = useState<string | null>(null);

  // Refresh tile highlights whenever Control Panel opens (mirrors Activity.onResume sync)
  useEffect(() => {
    if (activePanel === 'controls') {
      setLastSyncedAt(
        new Date().toLocaleTimeString('en-US', {
          hour: 'numeric',
          minute: '2-digit',
          hour12: true,
        })
      );
    }
  }, [activePanel]);

  // Lightweight translucent solid-color scrims — NO GPU RenderEffect blur (Nokia 2.4 safe)
  const scrimBg =
    state.theme === 'amoled'
      ? 'rgba(0, 0, 0, 0.96)'
      : isDark
      ? 'rgba(15, 16, 20, 0.94)'
      : 'rgba(244, 243, 239, 0.96)';

  const cardSurface = isDark
    ? 'border-white/10 bg-zinc-900/92 text-zinc-100'
    : 'border-zinc-900/10 bg-white/95 text-zinc-900';

  const mutedText = isDark ? 'text-zinc-400' : 'text-zinc-500';
  const currentTrack =
    OFFLINE_MEDIA_TRACKS[state.os.mediaTrackIndex % OFFLINE_MEDIA_TRACKS.length];

  // Ordered, API-compatible tile lists
  const orderedIds = useMemo(() => {
    const seen = new Set<string>();
    const merged: string[] = [];
    for (const id of state.os.controlPanelTileOrder) {
      if (TILE_DEF_MAP.has(id) && !seen.has(id)) {
        seen.add(id);
        merged.push(id);
      }
    }
    for (const id of DEFAULT_CONTROL_TILE_ORDER) {
      if (!seen.has(id)) {
        seen.add(id);
        merged.push(id);
      }
    }
    return merged;
  }, [state.os.controlPanelTileOrder]);

  const hiddenSet = useMemo(
    () => new Set(state.os.controlPanelHiddenTileIds),
    [state.os.controlPanelHiddenTileIds]
  );

  const compatibleTiles = useMemo(
    () =>
      orderedIds
        .map((id) => TILE_DEF_MAP.get(id))
        .filter(
          (tile): tile is ControlTileDefinition =>
            tile !== undefined && tile.minApi <= state.os.simulatedApiLevel
        ),
    [orderedIds, state.os.simulatedApiLevel]
  );

  const activeTiles = useMemo(
    () => compatibleTiles.filter((t) => !hiddenSet.has(t.id)),
    [compatibleTiles, hiddenSet]
  );

  const hiddenTiles = useMemo(
    () => compatibleTiles.filter((t) => hiddenSet.has(t.id)),
    [compatibleTiles, hiddenSet]
  );

  const hiddenByApiCount = useMemo(
    () => CONTROL_TILE_LIBRARY.filter((t) => t.minApi > state.os.simulatedApiLevel).length,
    [state.os.simulatedApiLevel]
  );

  const handlePanelPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (editMode) return;
    const target = e.target as HTMLElement | null;
    if (target?.closest('input, button, [data-no-panel-drag="true"]')) return;
    dragStartY.current = e.clientY;
    setIsDraggingClose(true);
  };

  const handlePanelPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (dragStartY.current === null) return;
    const dy = e.clientY - dragStartY.current;
    if (dy < 0) setDragY(dy);
  };

  const handlePanelPointerEnd = () => {
    if (dragStartY.current === null) return;
    const shouldClose = dragY < -72;
    dragStartY.current = null;
    setIsDraggingClose(false);
    setDragY(0);
    if (shouldClose) onClose();
  };

  const openWriteSettingsPrompt = (featureLabel: string) => {
    setPermPrompt({
      kind: 'WRITE_SETTINGS',
      title: 'Modify system settings',
      body: `${featureLabel} needs Android's Modify System Settings permission so GridLaunch can adjust this directly without leaving the home screen.`,
      intentName: 'Settings.ACTION_MANAGE_WRITE_SETTINGS',
      grantLabel: 'Open Settings',
    });
  };

  const openNotifPolicyPrompt = (featureLabel: string) => {
    setPermPrompt({
      kind: 'NOTIFICATION_POLICY',
      title: 'Do Not Disturb access',
      body: `${featureLabel} needs Do Not Disturb access so GridLaunch can switch between Sound, Vibrate, Silent, and Do Not Disturb cleanly.`,
      intentName: 'Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS',
      grantLabel: 'Open Settings',
    });
  };

  const openAccessibilityScreenshotPrompt = () => {
    setPermPrompt({
      kind: 'ACCESSIBILITY',
      title: 'AccessibilityService disclosure',
      body: 'To capture a screenshot (Android 9+ GLOBAL_ACTION_TAKE_SCREENSHOT), GridLaunch uses its optional Accessibility Service. It never reads screen text, keystrokes, or personal data.',
      intentName: 'Settings.ACTION_ACCESSIBILITY_SETTINGS',
      grantLabel: 'Agree & enable',
    });
  };

  const handleBrightnessChange = (val: number) => {
    if (!state.os.writeSettingsGranted) {
      openWriteSettingsPrompt('Live brightness');
      return;
    }
    setBrightness(val);
    if (adaptiveBrightnessOn) setAdaptiveBrightnessOn(false);
  };

  const hideTile = (tileId: ControlTileId) => {
    const nextHidden = Array.from(new Set([...state.os.controlPanelHiddenTileIds, tileId]));
    onUpdateOs({ controlPanelHiddenTileIds: nextHidden });
  };

  const addTile = (tileId: ControlTileId) => {
    const nextHidden = state.os.controlPanelHiddenTileIds.filter((id) => id !== tileId);
    const nextOrder = orderedIds.filter((id) => id !== tileId);
    // Insert right after last currently active tile for predictable placement
    const lastActiveIdx = nextOrder.reduce(
      (acc, id, idx) => (!nextHidden.includes(id) ? idx : acc),
      -1
    );
    nextOrder.splice(lastActiveIdx + 1, 0, tileId);
    onUpdateOs({
      controlPanelTileOrder: nextOrder,
      controlPanelHiddenTileIds: nextHidden,
    });
  };

  const moveTileOrder = (sourceId: string, targetId: string) => {
    if (sourceId === targetId) return;
    const nextOrder = [...orderedIds];
    const fromIdx = nextOrder.indexOf(sourceId);
    const toIdx = nextOrder.indexOf(targetId);
    if (fromIdx === -1 || toIdx === -1) return;
    const [moved] = nextOrder.splice(fromIdx, 1);
    nextOrder.splice(toIdx, 0, moved);
    onUpdateOs({ controlPanelTileOrder: nextOrder });
  };

  const stepActiveTile = (tileId: string, direction: -1 | 1) => {
    const visibleIndex = activeTiles.findIndex((t) => t.id === tileId);
    const swapIndex = visibleIndex + direction;
    if (visibleIndex < 0 || swapIndex < 0 || swapIndex >= activeTiles.length) return;
    moveTileOrder(tileId, activeTiles[swapIndex].id);
  };

  const resetTilesToDefault = () => {
    onUpdateOs({
      controlPanelTileOrder: [...DEFAULT_CONTROL_TILE_ORDER],
      controlPanelHiddenTileIds: [...DEFAULT_CONTROL_TILE_HIDDEN],
    });
    onNotify('Control Panel layout reset to default');
  };

  const openAppByIdOrFallback = (preferredIds: string[], fallbackMsg: string) => {
    for (const id of preferredIds) {
      const app = appById.get(id);
      if (app) {
        onClose();
        onOpenApp(app);
        return;
      }
    }
    onNotify(fallbackMsg);
  };

  const getTileState = (tile: ControlTileDefinition): { active: boolean; sub: string } => {
    switch (tile.id) {
      case 'wifi':
        return {
          active: wifiOn && !airplaneOn,
          sub: airplaneOn ? 'Airplane' : wifiOn ? 'Internet' : 'Off',
        };
      case 'mobile_data':
        return {
          active: dataOn && !airplaneOn,
          sub: airplaneOn ? 'Off' : dataOn ? '4G LTE' : 'Off',
        };
      case 'hotspot':
        return { active: hotspotOn && !airplaneOn, sub: hotspotOn ? 'Active' : 'Off' };
      case 'bluetooth':
        return { active: btOn, sub: btOn ? 'On' : 'Off' };
      case 'airplane':
        return { active: airplaneOn, sub: airplaneOn ? 'On' : 'Off' };
      case 'nearby_share':
        return { active: nearbyShareOn, sub: nearbyShareOn ? 'Visible' : 'Off' };
      case 'internet_panel':
        return {
          active: (wifiOn || dataOn) && !airplaneOn,
          sub: airplaneOn ? 'Offline' : wifiOn ? 'Wi-Fi' : '4G',
        };
      case 'flashlight':
        return { active: torchOn, sub: torchOn ? 'On' : 'Off' };
      case 'auto_rotate':
        return { active: autoRotate, sub: autoRotate ? 'On' : 'Locked' };
      case 'sound_mode':
        return {
          active: ringer !== 'silent',
          sub: ringer.charAt(0).toUpperCase() + ringer.slice(1),
        };
      case 'dnd':
        return { active: dndOn, sub: dndOn ? 'Muted' : 'Off' };
      case 'location':
        return { active: locationOn, sub: locationOn ? 'On' : 'Off' };
      case 'battery_saver':
        return { active: batterySaverOn, sub: batterySaverOn ? 'On' : 'Off' };
      case 'adaptive_brightness':
        return { active: adaptiveBrightnessOn, sub: adaptiveBrightnessOn ? 'Auto' : 'Manual' };
      case 'dark_theme':
        return {
          active: isDark,
          sub: state.theme === 'amoled' ? 'AMOLED' : isDark ? 'Dark' : 'Light',
        };
      case 'night_light':
        return { active: nightLightOn, sub: nightLightOn ? 'Warm' : 'Off' };
      case 'screen_timeout':
        return { active: false, sub: TIMEOUT_OPTIONS[timeoutIndex] };
      case 'color_inversion':
        return { active: invertColorOn, sub: invertColorOn ? 'Inverted' : 'Off' };
      case 'camera_access':
        return { active: cameraAccessOn, sub: cameraAccessOn ? 'Allowed' : 'Blocked' };
      case 'mic_access':
        return { active: micAccessOn, sub: micAccessOn ? 'Allowed' : 'Blocked' };
      case 'screen_record':
        return {
          active: recordingOn,
          sub: recordingOn
            ? 'Captured'
            : state.os.accessibilityLockEnabled
            ? 'Ready'
            : 'Needs A11y',
        };
      case 'alarm':
        return { active: false, sub: '07:00' };
      case 'calculator':
        return { active: false, sub: 'Quick' };
      case 'launcher_settings':
        return { active: false, sub: 'GridLaunch' };
    }
  };

  const handleTileClick = (tile: ControlTileDefinition) => {
    switch (tile.id) {
      case 'wifi':
        setWifiOn((v) => !v);
        onNotify(`Opens ${tile.intentHint}`);
        return;
      case 'mobile_data':
        setDataOn((v) => !v);
        onNotify(`Opens ${tile.intentHint}`);
        return;
      case 'hotspot':
        setHotspotOn((v) => !v);
        onNotify(`Opens ${tile.intentHint}`);
        return;
      case 'bluetooth':
        setBtOn((v) => !v);
        onNotify(`Opens ${tile.intentHint}`);
        return;
      case 'airplane':
        setAirplaneOn((v) => !v);
        onNotify(`Opens ${tile.intentHint}`);
        return;
      case 'nearby_share':
        setNearbyShareOn((v) => !v);
        onNotify(`Opens ${tile.intentHint}`);
        return;
      case 'internet_panel':
        setWifiOn((v) => !v);
        onNotify(`Opens ${tile.intentHint}`);
        return;
      case 'flashlight':
        setTorchOn((v) => !v);
        onNotify(
          `CameraManager.setTorchMode(${!torchOn}) · safe CameraAccessException handling`
        );
        return;
      case 'auto_rotate':
        if (!state.os.writeSettingsGranted) {
          openWriteSettingsPrompt('Auto-rotate');
          return;
        }
        setAutoRotate((v) => !v);
        onNotify(
          `ACCELEROMETER_ROTATION = ${!autoRotate ? 1 : 0}`
        );
        return;
      case 'sound_mode': {
        if (!state.os.notificationPolicyGranted) {
          openNotifPolicyPrompt('Sound / Vibrate / Silent');
          return;
        }
        const next: RingerMode =
          ringer === 'sound' ? 'vibrate' : ringer === 'vibrate' ? 'silent' : 'sound';
        setRinger(next);
        onNotify(`AudioManager.ringerMode = ${next.toUpperCase()}`);
        return;
      }
      case 'dnd':
        if (!state.os.notificationPolicyGranted) {
          openNotifPolicyPrompt('Do Not Disturb');
          return;
        }
        setDndOn((v) => !v);
        onNotify(
          `NotificationManager.setInterruptionFilter(${!dndOn ? 'PRIORITY' : 'ALL'})`
        );
        return;
      case 'location':
        setLocationOn((v) => !v);
        onNotify(`Opens ${tile.intentHint}`);
        return;
      case 'battery_saver':
        setBatterySaverOn((v) => !v);
        onNotify(`Opens ${tile.intentHint}`);
        return;
      case 'adaptive_brightness':
        if (!state.os.writeSettingsGranted) {
          openWriteSettingsPrompt('Auto-brightness');
          return;
        }
        setAdaptiveBrightnessOn((v) => !v);
        onNotify(
          `SCREEN_BRIGHTNESS_MODE = ${!adaptiveBrightnessOn ? 'AUTOMATIC' : 'MANUAL'}`
        );
        return;
      case 'dark_theme':
        onThemeChange(isDark ? 'light' : 'dark');
        onNotify(
          `Launcher ${isDark ? 'Light' : 'Dark'} · system uses Settings.ACTION_DISPLAY_SETTINGS`
        );
        return;
      case 'night_light':
        setNightLightOn((v) => !v);
        onNotify(`Opens ${tile.intentHint}`);
        return;
      case 'screen_timeout': {
        if (!state.os.writeSettingsGranted) {
          openWriteSettingsPrompt('Screen timeout');
          return;
        }
        const nextIdx = (timeoutIndex + 1) % TIMEOUT_OPTIONS.length;
        setTimeoutIndex(nextIdx);
        onNotify(`SCREEN_OFF_TIMEOUT = ${TIMEOUT_OPTIONS[nextIdx]}`);
        return;
      }
      case 'color_inversion':
        setInvertColorOn((v) => !v);
        onNotify(`Opens ${tile.intentHint}`);
        return;
      case 'camera_access':
        setCameraAccessOn((v) => !v);
        onNotify(`Opens ${tile.intentHint}`);
        return;
      case 'mic_access':
        setMicAccessOn((v) => !v);
        onNotify(`Opens ${tile.intentHint}`);
        return;
      case 'screen_record':
        if (!state.os.accessibilityLockEnabled) {
          openAccessibilityScreenshotPrompt();
          return;
        }
        setRecordingOn(true);
        onNotify('GLOBAL_ACTION_TAKE_SCREENSHOT triggered');
        window.setTimeout(() => setRecordingOn(false), 900);
        return;
      case 'alarm':
        openAppByIdOrFallback(['clock', 'alarm'], `Opens ${tile.intentHint}`);
        return;
      case 'calculator':
        openAppByIdOrFallback(['calculator'], `Opens ${tile.intentHint}`);
        return;
      case 'launcher_settings':
        onClose();
        onOpenSettings();
        return;
    }
  };

  const visibleNotifications = notifications.filter(
    (n) => !state.os.dismissedNotificationAppIds.includes(n.appId)
  );

  return (
    <div
      className={`animate-sheet-in absolute inset-0 z-40 flex flex-col justify-between px-3.5 pb-4 pt-3 ${
        isDraggingClose ? '' : 'transition-transform duration-200 ease-out'
      }`}
      style={{
        backgroundColor: scrimBg,
        transform: dragY < 0 ? `translate3d(0, ${dragY}px, 0)` : undefined,
      }}
      onPointerDown={handlePanelPointerDown}
      onPointerMove={handlePanelPointerMove}
      onPointerUp={handlePanelPointerEnd}
      onPointerCancel={handlePanelPointerEnd}
    >
      {/* Top Header: Clock + Edit Icon (Control Panel) + Battery + Close */}
      <div className="shrink-0 space-y-2.5">
        <div className="flex items-center justify-between px-1">
          <div>
            <div className="font-display text-lg font-semibold leading-none tabular-nums">
              {editMode ? 'Edit Control Panel' : timeString.replace(/\s?(AM|PM)/i, '')}
            </div>
            <div className={`mt-0.5 text-[10px] ${mutedText}`}>
              {editMode
                ? `${activeTiles.length} active · ${hiddenTiles.length} hidden`
                : activePanel === 'controls' && lastSyncedAt
                ? `${dateString} · Synced ${lastSyncedAt}`
                : dateString}
            </div>
          </div>
          <div className="flex items-center gap-1.5 text-[11px] font-medium tabular-nums">
            {!editMode && (
              <span className="mr-0.5 inline-flex items-center gap-1">
                <BatteryFull className="h-4 w-4" style={{ color: accentColor }} aria-hidden="true" />
                <span>84%</span>
              </span>
            )}
            {activePanel === 'controls' && (
              <button
                type="button"
                onClick={() => setEditMode((v) => !v)}
                aria-label={editMode ? 'Done editing tiles' : 'Edit Control Panel tiles'}
                title={editMode ? 'Done editing' : 'Edit tiles'}
                className="flex h-7 w-7 items-center justify-center rounded-full transition-colors"
                style={
                  editMode
                    ? { backgroundColor: accentColor, color: onAccent }
                    : {
                        backgroundColor: isDark ? 'rgba(255,255,255,0.1)' : 'rgba(24,24,27,0.1)',
                        color: isDark ? '#e4e4e7' : '#3f3f46',
                      }
                }
              >
                {editMode ? (
                  <Check className="h-3.5 w-3.5" aria-hidden="true" />
                ) : (
                  <Pencil className="h-3.5 w-3.5" aria-hidden="true" />
                )}
              </button>
            )}
            <button
              type="button"
              onClick={editMode ? () => setEditMode(false) : onClose}
              aria-label={editMode ? 'Exit edit mode' : 'Close panel'}
              className={`flex h-7 w-7 items-center justify-center rounded-full ${
                isDark ? 'bg-white/10 text-zinc-200' : 'bg-zinc-900/10 text-zinc-700'
              }`}
            >
              <X className="h-3.5 w-3.5" aria-hidden="true" />
            </button>
          </div>
        </div>

        {/* Clean Split Switcher (Notifications | Control Panel) */}
        {!editMode && (
          <div
            className={`grid grid-cols-2 gap-1 rounded-xl p-0.5 text-[11px] font-medium ${
              isDark ? 'bg-white/8' : 'bg-zinc-900/8'
            }`}
          >
            <button
              type="button"
              onClick={() => onSwitchPanel('notifications')}
              className={`flex items-center justify-center gap-1.5 rounded-lg py-1.5 transition-colors ${
                activePanel === 'notifications'
                  ? isDark
                    ? 'bg-zinc-800 text-white'
                    : 'bg-white text-zinc-900 shadow-xs'
                  : mutedText
              }`}
            >
              <Bell className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Notifications</span>
            </button>
            <button
              type="button"
              onClick={() => onSwitchPanel('controls')}
              className={`flex items-center justify-center gap-1.5 rounded-lg py-1.5 transition-colors ${
                activePanel === 'controls'
                  ? isDark
                    ? 'bg-zinc-800 text-white'
                    : 'bg-white text-zinc-900 shadow-xs'
                  : mutedText
              }`}
            >
              <SlidersHorizontal className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Control Panel</span>
            </button>
          </div>
        )}
      </div>

      {/* PANEL BODY */}
      <div className="thin-scroll my-3 flex-1 space-y-2.5 overflow-y-auto pr-0.5">
        {activePanel === 'notifications' ? (
          <>
            {!state.os.notificationListenerEnabled ? (
              <div className={`rounded-2xl border p-4 text-center ${cardSurface}`}>
                <Bell className="mx-auto h-6 w-6 opacity-70" style={{ color: accentColor }} aria-hidden="true" />
                <h4 className="mt-2 text-xs font-semibold">Notification Access required</h4>
                <p className={`mt-1 text-[10px] leading-relaxed ${mutedText}`}>
                  GridLaunch reads active notifications locally via NotificationListenerService to show grouped previews inside your launcher. Sensitive OTP codes stay redacted.
                </p>
                <button
                  type="button"
                  onClick={() => setNotifDisclosureOpen(true)}
                  className="mt-3 h-8 rounded-xl px-4 text-[11px] font-medium"
                  style={{ backgroundColor: accentColor, color: onAccent }}
                >
                  Enable Notification Access
                </button>
              </div>
            ) : visibleNotifications.length === 0 ? (
              <div
                className={`rounded-2xl border border-dashed p-6 text-center text-xs ${mutedText} ${
                  isDark ? 'border-zinc-800' : 'border-zinc-300'
                }`}
              >
                All caught up. No active notifications.
              </div>
            ) : (
              <>
                <div className="flex items-center justify-between px-1 text-[10px]">
                  <span className={mutedText}>
                    {visibleNotifications.length} grouped · swipe card to dismiss
                  </span>
                  <button
                    type="button"
                    onClick={onClearAllNotifications}
                    className="font-semibold"
                    style={{ color: accentColor }}
                  >
                    Clear All
                  </button>
                </div>

                {visibleNotifications.map((n) => {
                  const app = appById.get(n.appId);
                  const redacted = n.isSensitiveOtp && state.os.otpRedactionEnabled;
                  const offsetX = cardDragX[n.appId] ?? 0;
                  return (
                    <div
                      key={n.appId}
                      data-no-panel-drag="true"
                      style={{
                        transform: offsetX ? `translate3d(${offsetX}px, 0, 0)` : undefined,
                        opacity: offsetX ? Math.max(0.3, 1 - Math.abs(offsetX) / 180) : 1,
                      }}
                      onPointerDown={(e) => {
                        cardDragRef.current = { id: n.appId, startX: e.clientX };
                      }}
                      onPointerMove={(e) => {
                        if (cardDragRef.current?.id !== n.appId) return;
                        setCardDragX((prev) => ({
                          ...prev,
                          [n.appId]: e.clientX - cardDragRef.current!.startX,
                        }));
                      }}
                      onPointerUp={() => {
                        if (cardDragRef.current?.id !== n.appId) return;
                        const dx = cardDragX[n.appId] ?? 0;
                        cardDragRef.current = null;
                        if (Math.abs(dx) > 75) {
                          onDismissNotification(n.appId);
                        }
                        setCardDragX((prev) => {
                          const next = { ...prev };
                          delete next[n.appId];
                          return next;
                        });
                      }}
                      onPointerCancel={() => {
                        cardDragRef.current = null;
                        setCardDragX((prev) => {
                          const next = { ...prev };
                          delete next[n.appId];
                          return next;
                        });
                      }}
                      className={`rounded-2xl border p-3 transition-transform duration-150 ${cardSurface}`}
                    >
                      <button
                        type="button"
                        onClick={() => {
                          if (app) {
                            onOpenApp(app);
                            onClose();
                          }
                        }}
                        className="flex w-full items-start gap-2.5 text-left"
                      >
                        {app && (
                          <div className="shrink-0 pt-0.5">
                            <AppIconBadge
                              app={app}
                              theme={state.theme}
                              shape={state.grid.iconShape}
                              iconPackId={state.os.iconPackId}
                              size="sm"
                              materialYouAccent={accentColor}
                              materialYouEnabled={state.materialYouEnabled}
                              normalized={state.grid.iconNormalization}
                            />
                          </div>
                        )}
                        <div className="min-w-0 flex-1">
                          <div className="flex items-center justify-between gap-2">
                            <span className="truncate text-[11px] font-semibold">
                              {app ? getAppLabel(app) : n.appId}{' '}
                              <span className={`font-normal ${mutedText}`}>· {n.count}</span>
                            </span>
                            <span className={`shrink-0 text-[9px] ${mutedText}`}>
                              {n.receivedAtLabel}
                            </span>
                          </div>
                          <p className={`mt-0.5 line-clamp-2 text-[10px] leading-snug ${mutedText}`}>
                            {redacted
                              ? 'Sensitive verification code hidden (Android 15+ protection).'
                              : n.previewText}
                          </p>
                        </div>
                      </button>
                    </div>
                  );
                })}
              </>
            )}
          </>
        ) : editMode ? (
          /* CONTROL PANEL EDIT MODE (Active Tiles + Hidden / Available Tiles) */
          <div className="space-y-3" data-no-panel-drag="true">
            <div className="flex items-center justify-between gap-2 px-0.5">
              <span className={`text-[10px] leading-snug ${mutedText}`}>
                Drag or use arrows to reorder. Changes save locally.
              </span>
              <button
                type="button"
                onClick={resetTilesToDefault}
                className={`inline-flex shrink-0 items-center gap-1 rounded-lg border px-2 py-1 text-[10px] font-medium ${
                  isDark ? 'border-zinc-700 text-zinc-200 hover:bg-zinc-800' : 'border-zinc-300 text-zinc-700 hover:bg-zinc-200/70'
                }`}
              >
                <RotateCcw className="h-3 w-3" aria-hidden="true" />
                <span>Reset to Default</span>
              </button>
            </div>

            {/* Active Tiles Section */}
            <section className="space-y-1.5">
              <div className="flex items-center justify-between px-1">
                <h4 className={`text-[10px] font-semibold uppercase tracking-wider ${mutedText}`}>
                  Active Tiles ({activeTiles.length})
                </h4>
                <span className={`text-[9px] ${mutedText}`}>Tap − to hide</span>
              </div>

              {activeTiles.length === 0 ? (
                <div
                  className={`rounded-2xl border border-dashed p-4 text-center text-[11px] ${mutedText} ${
                    isDark ? 'border-zinc-800' : 'border-zinc-300'
                  }`}
                >
                  All tiles are hidden. Add tiles below to populate your Control Panel.
                </div>
              ) : (
                <div className="space-y-1.5">
                  {activeTiles.map((tile, idx) => {
                    const Icon = TILE_ICON_MAP[tile.iconName] ?? Settings;
                    const isOver = dragOverTileId === tile.id && draggingTileId !== tile.id;
                    return (
                      <div
                        key={tile.id}
                        draggable
                        onDragStart={() => setDraggingTileId(tile.id)}
                        onDragEnd={() => {
                          setDraggingTileId(null);
                          setDragOverTileId(null);
                        }}
                        onDragOver={(e) => {
                          e.preventDefault();
                          setDragOverTileId(tile.id);
                        }}
                        onDragLeave={() => {
                          if (dragOverTileId === tile.id) setDragOverTileId(null);
                        }}
                        onDrop={(e) => {
                          e.preventDefault();
                          if (draggingTileId) {
                            moveTileOrder(draggingTileId, tile.id);
                          }
                          setDraggingTileId(null);
                          setDragOverTileId(null);
                        }}
                        className={`flex items-center justify-between gap-2 rounded-xl border px-2.5 py-2 transition-colors ${cardSurface} ${
                          draggingTileId === tile.id ? 'opacity-50' : ''
                        }`}
                        style={isOver ? { borderColor: accentColor } : undefined}
                      >
                        <div className="flex min-w-0 items-center gap-2">
                          <GripVertical
                            className={`h-3.5 w-3.5 shrink-0 cursor-grab ${mutedText}`}
                            aria-hidden="true"
                          />
                          <div
                            className="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg"
                            style={{
                              backgroundColor: isDark ? 'rgba(255,255,255,0.08)' : 'rgba(24,24,27,0.06)',
                            }}
                          >
                            <Icon className="h-3.5 w-3.5" style={{ color: accentColor }} aria-hidden="true" />
                          </div>
                          <div className="min-w-0">
                            <div className="truncate text-[11px] font-semibold leading-tight">
                              {tile.label}
                              {tile.minApi >= 31 && (
                                <span className={`ml-1 font-mono text-[8px] ${mutedText}`}>A12+</span>
                              )}
                            </div>
                            <div className={`truncate text-[9px] ${mutedText}`}>
                              {tile.requiredPermission === 'WRITE_SETTINGS'
                                ? 'Direct · Write Settings'
                                : tile.requiredPermission === 'NOTIFICATION_POLICY'
                                ? 'Direct · DND Policy'
                                : tile.requiredPermission === 'ACCESSIBILITY'
                                ? 'Direct · Accessibility'
                                : tile.restrictedFallback
                                ? 'Native Settings Panel'
                                : 'Direct · 1-tap'}
                            </div>
                          </div>
                        </div>
                        <div className="flex shrink-0 items-center gap-1">
                          <button
                            type="button"
                            disabled={idx === 0}
                            onClick={() => stepActiveTile(tile.id, -1)}
                            aria-label={`Move ${tile.label} up`}
                            className="flex h-6 w-6 items-center justify-center rounded-md border border-zinc-500/25 disabled:opacity-30"
                          >
                            <ArrowUp className="h-3 w-3" aria-hidden="true" />
                          </button>
                          <button
                            type="button"
                            disabled={idx === activeTiles.length - 1}
                            onClick={() => stepActiveTile(tile.id, 1)}
                            aria-label={`Move ${tile.label} down`}
                            className="flex h-6 w-6 items-center justify-center rounded-md border border-zinc-500/25 disabled:opacity-30"
                          >
                            <ArrowDown className="h-3 w-3" aria-hidden="true" />
                          </button>
                          <button
                            type="button"
                            onClick={() => hideTile(tile.id)}
                            aria-label={`Hide ${tile.label}`}
                            title="Hide tile"
                            className="flex h-6 w-6 items-center justify-center rounded-md bg-rose-500/15 text-rose-500 hover:bg-rose-500/25"
                          >
                            <Minus className="h-3.5 w-3.5" aria-hidden="true" />
                          </button>
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </section>

            {/* Hidden / Available Tiles Section */}
            <section className="space-y-1.5 pt-1">
              <div className="flex items-center justify-between px-1">
                <h4 className={`text-[10px] font-semibold uppercase tracking-wider ${mutedText}`}>
                  Hidden / Available Tiles ({hiddenTiles.length})
                </h4>
                <span className={`text-[9px] ${mutedText}`}>Tap + to add</span>
              </div>

              {hiddenTiles.length === 0 ? (
                <div
                  className={`rounded-2xl border border-dashed p-3 text-center text-[10px] ${mutedText} ${
                    isDark ? 'border-zinc-800' : 'border-zinc-300'
                  }`}
                >
                  Every available tile is currently shown in your Control Panel.
                </div>
              ) : (
                <div className="space-y-1.5">
                  {hiddenTiles.map((tile) => {
                    const Icon = TILE_ICON_MAP[tile.iconName] ?? Settings;
                    return (
                      <div
                        key={tile.id}
                        className={`flex items-center justify-between gap-2 rounded-xl border border-dashed px-2.5 py-2 ${cardSurface}`}
                      >
                        <div className="flex min-w-0 items-center gap-2">
                          <div
                            className="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg opacity-80"
                            style={{
                              backgroundColor: isDark ? 'rgba(255,255,255,0.06)' : 'rgba(24,24,27,0.05)',
                            }}
                          >
                            <Icon className="h-3.5 w-3.5" aria-hidden="true" />
                          </div>
                          <div className="min-w-0">
                            <div className="truncate text-[11px] font-medium leading-tight">
                              {tile.label}
                              {tile.minApi >= 31 && (
                                <span className={`ml-1 font-mono text-[8px] ${mutedText}`}>A12+</span>
                              )}
                            </div>
                            <div className={`truncate text-[9px] ${mutedText}`}>
                              {tile.category}
                            </div>
                          </div>
                        </div>
                        <button
                          type="button"
                          onClick={() => addTile(tile.id)}
                          aria-label={`Add ${tile.label}`}
                          title="Add tile"
                          className="flex h-6 w-6 shrink-0 items-center justify-center rounded-md text-white"
                          style={{ backgroundColor: accentColor, color: onAccent }}
                        >
                          <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                        </button>
                      </div>
                    );
                  })}
                </div>
              )}

              {hiddenByApiCount > 0 && (
                <p className={`px-1 pt-1 text-[9px] leading-snug ${mutedText}`}>
                  {hiddenByApiCount} Android 12+ tile{hiddenByApiCount === 1 ? '' : 's'} (Internet panel, Camera/Mic access) hidden on API {state.os.simulatedApiLevel}. Switch preview level in Settings to inspect.
                </p>
              )}
            </section>
          </div>
        ) : (
          /* NORMAL CONTROL PANEL VIEW (Top-Right Swipe Down) */
          <div className="space-y-2.5">
            {/* Compact Sliders Card: Brightness + Media/Ring Volume */}
            <div className={`space-y-2.5 rounded-2xl border p-3 ${cardSurface}`}>
              <SliderRow
                icon={Sun}
                label={state.os.writeSettingsGranted ? 'Brightness' : 'Brightness (tap to grant)'}
                value={brightness}
                accent={accentColor}
                mutedClass={mutedText}
                onChange={handleBrightnessChange}
              />
              <SliderRow
                icon={Volume2}
                label="Media volume"
                value={mediaVolume}
                accent={accentColor}
                mutedClass={mutedText}
                onChange={setMediaVolume}
              />
              <SliderRow
                icon={ringer === 'silent' ? VolumeX : Bell}
                label="Ring volume"
                value={ringVolume}
                accent={accentColor}
                mutedClass={mutedText}
                onChange={setRingVolume}
              />
            </div>

            {/* Active Quick Toggle Tiles Only (low-RAM flat vector icons) */}
            {activeTiles.length === 0 ? (
              <div
                className={`rounded-2xl border border-dashed p-5 text-center text-[11px] ${mutedText} ${
                  isDark ? 'border-zinc-800' : 'border-zinc-300'
                }`}
              >
                No tiles pinned.
                <button
                  type="button"
                  onClick={() => setEditMode(true)}
                  className="ml-1.5 font-semibold underline"
                  style={{ color: accentColor }}
                >
                  Edit tiles
                </button>
              </div>
            ) : (
              <div className="grid grid-cols-3 gap-2">
                {activeTiles.map((tile) => {
                  const Icon =
                    tile.id === 'sound_mode' && ringer === 'silent'
                      ? VolumeX
                      : TILE_ICON_MAP[tile.iconName] ?? Settings;
                  const tileState = getTileState(tile);
                  return (
                    <QuickTile
                      key={tile.id}
                      icon={Icon}
                      label={tile.label}
                      sub={tileState.sub}
                      active={tileState.active}
                      isDark={isDark}
                      accent={accentColor}
                      onAccent={onAccent}
                      onClick={() => handleTileClick(tile)}
                    />
                  );
                })}
              </div>
            )}

            {/* Compact Media Playback Card */}
            <div className={`flex items-center justify-between gap-2 rounded-2xl border p-3 ${cardSurface}`}>
              <div className="min-w-0">
                <div className="truncate text-[11px] font-semibold">{currentTrack.title}</div>
                <div className={`truncate text-[10px] ${mutedText}`}>{currentTrack.artist}</div>
              </div>
              <div className="flex shrink-0 items-center gap-1">
                <button
                  type="button"
                  aria-label="Previous track"
                  onClick={() =>
                    onUpdateOs({
                      mediaTrackIndex:
                        (state.os.mediaTrackIndex - 1 + OFFLINE_MEDIA_TRACKS.length) %
                        OFFLINE_MEDIA_TRACKS.length,
                    })
                  }
                  className="flex h-7 w-7 items-center justify-center rounded-full hover:bg-white/10"
                >
                  <SkipBack className="h-3.5 w-3.5" aria-hidden="true" />
                </button>
                <button
                  type="button"
                  aria-label={state.os.mediaPlaying ? 'Pause' : 'Play'}
                  onClick={() => onUpdateOs({ mediaPlaying: !state.os.mediaPlaying })}
                  className="flex h-8 w-8 items-center justify-center rounded-full"
                  style={{ backgroundColor: accentColor, color: onAccent }}
                >
                  {state.os.mediaPlaying ? (
                    <Pause className="h-3.5 w-3.5" aria-hidden="true" />
                  ) : (
                    <Play className="h-3.5 w-3.5 translate-x-[0.5px]" aria-hidden="true" />
                  )}
                </button>
                <button
                  type="button"
                  aria-label="Next track"
                  onClick={() =>
                    onUpdateOs({
                      mediaTrackIndex: (state.os.mediaTrackIndex + 1) % OFFLINE_MEDIA_TRACKS.length,
                    })
                  }
                  className="flex h-7 w-7 items-center justify-center rounded-full hover:bg-white/10"
                >
                  <SkipForward className="h-3.5 w-3.5" aria-hidden="true" />
                </button>
              </div>
            </div>
          </div>
        )}
      </div>

      {/* Bottom Grab Handle / Done Bar */}
      {editMode ? (
        <button
          type="button"
          onClick={() => setEditMode(false)}
          className="h-9 w-full shrink-0 rounded-xl text-xs font-semibold"
          style={{ backgroundColor: accentColor, color: onAccent }}
        >
          Done editing ({activeTiles.length} active)
        </button>
      ) : (
        <button
          type="button"
          onClick={onClose}
          aria-label="Swipe up or tap to close panel"
          className="mx-auto flex shrink-0 flex-col items-center gap-1 pt-1"
        >
          <span className="h-1 w-12 rounded-full bg-zinc-500/50" />
          <span className={`text-[9px] ${mutedText}`}>Swipe up or press Back to return home</span>
        </button>
      )}

      {/* In-app NotificationListenerService Explanation Dialog */}
      {notifDisclosureOpen && (
        <div className="absolute inset-0 z-50 flex items-center justify-center bg-black/70 p-4">
          <div
            className={`w-full max-w-[290px] rounded-3xl border p-4 shadow-2xl ${
              isDark ? 'border-zinc-800 bg-zinc-900 text-zinc-100' : 'border-zinc-200 bg-white text-zinc-900'
            }`}
          >
            <h4 className="text-sm font-semibold">Enable Notification Access</h4>
            <p className="mt-1.5 text-[11px] leading-relaxed opacity-85">
              GridLaunch uses <span className="font-mono text-[10px]">NotificationListenerService</span> strictly inside the launcher to group active notifications and show badges. Nothing leaves your device and Android 15+ OTP codes stay redacted.
            </p>
            <div className="mt-4 flex gap-2">
              <button
                type="button"
                onClick={() => setNotifDisclosureOpen(false)}
                className="h-8 flex-1 rounded-xl border border-zinc-500/40 text-xs"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  onUpdateOs({ notificationListenerEnabled: true });
                  setNotifDisclosureOpen(false);
                  onNotify('Notification Access enabled locally');
                }}
                className="h-8 flex-1 rounded-xl text-xs font-medium"
                style={{ backgroundColor: accentColor, color: onAccent }}
              >
                Allow
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Unified On-Demand Tile Permission Disclosure */}
      {permPrompt && (
        <div className="absolute inset-0 z-50 flex items-center justify-center bg-black/70 p-4">
          <div
            className={`w-full max-w-[294px] rounded-3xl border p-4 shadow-2xl ${
              isDark ? 'border-zinc-800 bg-zinc-900 text-zinc-100' : 'border-zinc-200 bg-white text-zinc-900'
            }`}
          >
            <h4 className="text-sm font-semibold">{permPrompt.title}</h4>
            <p className="mt-1.5 text-[11px] leading-relaxed opacity-85">{permPrompt.body}</p>
            <p className={`mt-2 rounded-lg border px-2 py-1 font-mono text-[9px] ${mutedText} ${isDark ? 'border-zinc-800 bg-zinc-950' : 'border-zinc-200 bg-zinc-50'}`}>
              {permPrompt.intentName}
            </p>
            <div className="mt-4 flex gap-2">
              <button
                type="button"
                onClick={() => setPermPrompt(null)}
                className="h-8 flex-1 rounded-xl border border-zinc-500/40 text-xs"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  if (permPrompt.kind === 'WRITE_SETTINGS') {
                    onUpdateOs({ writeSettingsGranted: true });
                    onNotify('WRITE_SETTINGS granted — brightness, rotate & timeout ready');
                  } else if (permPrompt.kind === 'NOTIFICATION_POLICY') {
                    onUpdateOs({ notificationPolicyGranted: true });
                    onNotify('DND policy granted — Sound mode & DND active');
                  } else {
                    onUpdateOs({
                      accessibilityLockEnabled: true,
                      accessibilityDisclosureAccepted: true,
                    });
                    onNotify('Accessibility enabled — Screenshot & lock gestures ready');
                  }
                  setPermPrompt(null);
                }}
                className="h-8 flex-1 rounded-xl text-xs font-medium"
                style={{ backgroundColor: accentColor, color: onAccent }}
              >
                {permPrompt.grantLabel}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

function SliderRow({
  icon: Icon,
  label,
  value,
  accent,
  mutedClass,
  onChange,
}: {
  icon: typeof Sun;
  label: string;
  value: number;
  accent: string;
  mutedClass: string;
  onChange: (val: number) => void;
}) {
  return (
    <div className="space-y-1">
      <div className="flex items-center justify-between text-[10px]">
        <span className={`inline-flex items-center gap-1.5 font-medium ${mutedClass}`}>
          <Icon className="h-3.5 w-3.5" aria-hidden="true" />
          <span>{label}</span>
        </span>
        <span className="font-mono tabular-nums">{value}%</span>
      </div>
      <input
        type="range"
        min={0}
        max={100}
        value={value}
        onChange={(e) => onChange(Number(e.target.value))}
        className="h-1.5 w-full cursor-pointer appearance-none rounded-lg bg-zinc-500/30"
        style={{ accentColor: accent }}
      />
    </div>
  );
}

function QuickTile({
  icon: Icon,
  label,
  sub,
  active,
  isDark,
  accent,
  onAccent,
  onClick,
}: {
  icon: typeof Wifi;
  label: string;
  sub: string;
  active: boolean;
  isDark: boolean;
  accent: string;
  onAccent: string;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      className={`flex flex-col items-start gap-1 rounded-2xl border p-2.5 text-left transition-colors ${
        active
          ? 'border-transparent'
          : isDark
          ? 'border-white/10 bg-zinc-900/85 text-zinc-200'
          : 'border-zinc-900/10 bg-white/95 text-zinc-800'
      }`}
      style={active ? { backgroundColor: accent, color: onAccent } : undefined}
    >
      <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
      <div className="min-w-0 w-full">
        <div className="truncate text-[10px] font-semibold leading-tight">{label}</div>
        <div className="truncate text-[9px] opacity-75">{sub}</div>
      </div>
    </button>
  );
}
