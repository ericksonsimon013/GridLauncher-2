import {
  Battery,
  Bell,
  Bluetooth,
  BookOpen,
  Calculator,
  CalendarDays,
  Camera,
  CheckSquare,
  Clock,
  CloudSun,
  Compass,
  FileText,
  Folder,
  Globe,
  HardDrive,
  Home,
  Image,
  Info,
  Lock,
  Mail,
  Map,
  MessageSquare,
  Mic,
  Music,
  PenTool,
  Phone,
  Radio,
  ScanLine,
  Settings,
  Shield,
  ShoppingBag,
  Sun,
  Timer,
  Users,
  Volume2,
  Wallet,
  Wifi,
} from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import type { AppEntry, BadgeStyleMode, IconPackId, IconShape, ThemeMode } from '../types/launcher';

const ICON_MAP: Record<string, LucideIcon> = {
  Antenna: Radio,
  Battery,
  Bell,
  Bluetooth,
  BookOpen,
  Calculator,
  CalendarDays,
  Camera,
  CheckSquare,
  Clock,
  CloudSun,
  Compass,
  FileText,
  Folder,
  Globe,
  HardDrive,
  Home,
  Image,
  Info,
  Lock,
  Mail,
  Map,
  MessageSquare,
  Mic,
  Music,
  PenTool,
  Phone,
  Radio,
  ScanLine,
  Settings,
  Shield,
  ShoppingBag,
  Sun,
  Timer,
  Users,
  Volume2,
  Wallet,
  Wifi,
};

export function resolveGlyph(name: string): LucideIcon {
  return ICON_MAP[name] ?? Folder;
}

interface AppIconBadgeProps {
  app: AppEntry;
  theme: ThemeMode;
  shape: IconShape;
  iconPackId?: IconPackId;
  size?: 'sm' | 'md' | 'lg';
  materialYouAccent?: string;
  materialYouEnabled?: boolean;
  isLocked?: boolean;
  badgeCount?: number;
  badgeStyle?: BadgeStyleMode;
  normalized?: boolean;
  surfaceTint?: string;
}

export function AppIconBadge({
  app,
  theme,
  shape,
  iconPackId = 'native',
  size = 'md',
  materialYouAccent,
  materialYouEnabled = true,
  isLocked = false,
  badgeCount = 0,
  badgeStyle = 'numeric',
  normalized = true,
  surfaceTint,
}: AppIconBadgeProps) {
  const Icon = resolveGlyph(app.iconName);
  const isDarkSurface = theme === 'dark' || theme === 'amoled';

  const sizeClass =
    size === 'sm' ? 'h-9 w-9' : size === 'lg' ? 'h-14 w-14' : 'h-12 w-12';
  const iconClass =
    size === 'sm' ? 'h-4 w-4' : size === 'lg' ? 'h-6 w-6' : 'h-5 w-5';

  const shapeClass =
    shape === 'circle'
      ? 'rounded-full'
      : shape === 'rounded'
      ? 'rounded-xl'
      : shape === 'teardrop'
      ? 'rounded-[18px] rounded-br-[4px]'
      : shape === 'hexagon'
      ? 'rounded-[8px]'
      : 'rounded-[16px]';

  const hexClipStyle =
    shape === 'hexagon'
      ? { clipPath: 'polygon(25% 5%, 75% 5%, 96% 50%, 75% 95%, 25% 95%, 4% 50%)' }
      : undefined;

  let bgColor: string;
  let fgColor: string;
  let borderColor: string;
  let strokeWidth = 1.85;

  if (iconPackId === 'mono-line') {
    bgColor = isDarkSurface ? (theme === 'amoled' ? '#070709' : '#141518') : '#f4f4f5';
    fgColor = isDarkSurface ? '#f4f4f5' : '#18181b';
    borderColor = isDarkSurface ? 'rgba(255,255,255,0.2)' : 'rgba(24,24,27,0.2)';
    strokeWidth = 1.75;
  } else if (iconPackId === 'outline-studio') {
    bgColor = isDarkSurface ? 'rgba(15,16,18,0.45)' : 'rgba(255,255,255,0.65)';
    fgColor = materialYouAccent ?? (isDarkSurface ? '#e4e4e7' : '#27272a');
    borderColor = materialYouAccent ?? (isDarkSurface ? 'rgba(255,255,255,0.35)' : 'rgba(24,24,27,0.35)');
    strokeWidth = 1.5;
  } else if (iconPackId === 'ceramic') {
    bgColor = isDarkSurface ? '#252422' : '#ebe7e1';
    fgColor = isDarkSurface ? '#e8dfd3' : '#3a332c';
    borderColor = isDarkSurface ? 'rgba(255,255,255,0.08)' : 'rgba(58,51,44,0.12)';
    strokeWidth = 1.65;
  } else {
    bgColor = materialYouEnabled
      ? isDarkSurface
        ? theme === 'amoled'
          ? '#121316'
          : '#1f2226'
        : surfaceTint ?? '#f3f2ef'
      : isDarkSurface
      ? app.toneDark
      : app.toneLight;

    fgColor = materialYouEnabled
      ? materialYouAccent ?? (isDarkSurface ? '#e4e4e7' : '#27272a')
      : isDarkSurface
      ? '#0d0e10'
      : '#ffffff';

    borderColor = materialYouEnabled
      ? isDarkSurface
        ? theme === 'amoled'
          ? 'rgba(255,255,255,0.14)'
          : 'rgba(255,255,255,0.10)'
        : 'rgba(24,24,27,0.10)'
      : 'rgba(0,0,0,0.06)';
  }

  return (
    <div className="relative shrink-0">
      <div
        className={`flex items-center justify-center border shadow-sm ${sizeClass} ${shapeClass}`}
        style={{
          backgroundColor: bgColor,
          color: fgColor,
          borderColor,
          ...hexClipStyle,
        }}
      >
        <Icon
          className={`${iconClass} ${normalized ? '' : 'scale-110'}`}
          strokeWidth={strokeWidth}
          aria-hidden="true"
        />
      </div>

      {isLocked && (
        <span
          title="Locked app"
          className="absolute -right-1 -top-1 flex h-4 w-4 items-center justify-center rounded-full border border-black/15 bg-zinc-900 text-zinc-100 dark:bg-zinc-100 dark:text-zinc-900"
        >
          <Lock className="h-2.5 w-2.5" strokeWidth={2.2} aria-hidden="true" />
        </span>
      )}

      {!isLocked && badgeCount > 0 && badgeStyle === 'dot' && (
        <span
          title={`${badgeCount} unread notifications`}
          className="absolute right-0 top-0 h-2.5 w-2.5 rounded-full ring-2 ring-black/25"
          style={{
            backgroundColor: materialYouAccent ?? (isDarkSurface ? '#f4f4f5' : '#18181b'),
          }}
        />
      )}

      {!isLocked && badgeCount > 0 && badgeStyle !== 'dot' && (
        <span
          title={`${badgeCount} unread notifications`}
          className="absolute -right-1 -top-1 flex min-w-[16px] items-center justify-center rounded-full px-1 text-[9px] font-semibold tabular-nums shadow-xs"
          style={{
            height: 16,
            backgroundColor:
              badgeStyle === 'tinted'
                ? isDarkSurface
                  ? app.toneDark
                  : app.toneLight
                : materialYouAccent ?? (isDarkSurface ? '#f4f4f5' : '#18181b'),
            color:
              badgeStyle === 'tinted'
                ? isDarkSurface
                  ? '#09090b'
                  : '#ffffff'
                : isDarkSurface
                ? '#09090b'
                : '#ffffff',
          }}
        >
          {badgeCount > 9 ? '9+' : badgeCount}
        </span>
      )}
    </div>
  );
}
