import {
  ChevronLeft,
  CircleAlert,
  CircleCheck,
  Dumbbell,
  Eye,
  EyeOff,
  KeyRound,
  LogOut,
  Mail,
  Monitor,
  Smartphone,
  Trash2,
  UserRound,
  type LucideIcon,
} from 'lucide-react-native';
import { View } from 'react-native';

import { tva, type VariantProps } from '@gluestack-ui/utils/nativewind-utils';

import { Icon } from '@/ui/icon';

/**
 * Every icon the app uses, under the name of what it means. Screens ask for a meaning, never for a
 * drawing, so an icon can be swapped here for the whole app. Add a meaning before using a new icon.
 */
const ICONS = {
  /** Stands in for the logo until there is one. */
  brand: Dumbbell,
  back: ChevronLeft,
  error: CircleAlert,
  done: CircleCheck,
  email: Mail,
  password: KeyRound,
  showPassword: Eye,
  hidePassword: EyeOff,
  profile: UserRound,
  phone: Smartphone,
  computer: Monitor,
  signOut: LogOut,
  delete: Trash2,
} satisfies Record<string, LucideIcon>;

export type IconName = keyof typeof ICONS;

/** The drawing behind a meaning, for gluestack parts that take an icon through `as`. */
export function iconFor(name: IconName): LucideIcon {
  return ICONS[name];
}

type AppIconProps = Omit<React.ComponentProps<typeof Icon>, 'as'> & { name: IconName };

/** An icon by meaning. Colour comes from a text colour class, size from `size` or h-/w- classes. */
function AppIcon({ name, ...props }: AppIconProps) {
  return <Icon as={ICONS[name]} {...props} />;
}

const tileStyle = tva({
  base: 'h-10 w-10 items-center justify-center rounded-md',
  variants: {
    /** What the row is about: plain data, the player's own things, something that pays out, done. */
    tone: {
      neutral: 'bg-secondary',
      primary: 'bg-primary-soft',
      xp: 'bg-xp-soft',
      success: 'bg-success-soft',
      danger: 'bg-secondary',
    },
    size: {
      default: '',
      lg: 'h-14 w-14',
    },
  },
});

const tileIconStyle = tva({
  base: 'h-5 w-5',
  variants: {
    tone: {
      neutral: 'text-muted-foreground',
      primary: 'text-primary',
      xp: 'text-xp',
      success: 'text-success',
      danger: 'text-destructive',
    },
    size: {
      default: '',
      lg: 'h-7 w-7',
    },
  },
});

type IconTileProps = VariantProps<typeof tileStyle> & { name: IconName; className?: string };

/** The icon that leads a row or a card, on its tinted square. */
function IconTile({ name, tone = 'neutral', size = 'default', className }: IconTileProps) {
  return (
    <View className={tileStyle({ tone, size, class: className })}>
      <AppIcon name={name} className={tileIconStyle({ tone, size })} />
    </View>
  );
}

/** The dumbbell on a primary square: the app's mark on the sign-in screens. */
function BrandMark() {
  return (
    <View className="h-16 w-16 items-center justify-center rounded-lg bg-primary">
      <AppIcon name="brand" className="h-8 w-8 text-primary-foreground" />
    </View>
  );
}

export { AppIcon, BrandMark, IconTile };
