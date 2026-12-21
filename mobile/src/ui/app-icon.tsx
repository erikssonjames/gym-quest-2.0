import {
  Activity,
  Archive,
  Award,
  Ban,
  Bell,
  BicepsFlexed,
  CalendarDays,
  CalendarRange,
  Camera,
  ChartColumn,
  ChartLine,
  Check,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  ChevronUp,
  CircleAlert,
  CircleArrowUp,
  CircleCheck,
  ClipboardList,
  Clock,
  CloudOff,
  Crown,
  Database,
  Download,
  Dumbbell,
  Ellipsis,
  Eye,
  EyeOff,
  FileText,
  Flag,
  Flame,
  Gavel,
  Gem,
  Gift,
  Hourglass,
  Image as ImageIcon,
  Images,
  Info,
  KeyRound,
  LayoutGrid,
  LifeBuoy,
  Lock,
  LogOut,
  Mail,
  Medal,
  MessageCircle,
  MessageSquareText,
  Minus,
  Monitor,
  Newspaper,
  Pencil,
  PersonStanding,
  Play,
  Plus,
  Scale,
  Search,
  Server,
  Settings,
  Share2,
  ShieldCheck,
  Smartphone,
  Sparkles,
  Target,
  ThumbsUp,
  Timer,
  Trash2,
  Trophy,
  UserCheck,
  UserPlus,
  UserRound,
  Users,
  Video,
  Weight,
  Workflow,
  X,
  Zap,
  createLucideIcon,
  type LucideIcon,
} from 'lucide-react-native';
import { View } from 'react-native';

import { tva, type VariantProps } from '@gluestack-ui/utils/nativewind-utils';

import { GLYPHS, type GlyphName } from '@/ui/art/glyphs';
import { Icon } from '@/ui/icon';

/**
 * One of HeroWeight's own drawings as an icon. It is made the way Lucide makes its own, so it takes
 * the same colour, size and line as the icons next to it.
 */
function glyph(name: GlyphName): LucideIcon {
  return createLucideIcon(`heroweight-${name}`, GLYPHS[name]);
}

/**
 * Every icon the app uses, under the name of what it means. Screens ask for a meaning, never for a
 * drawing, so an icon can be swapped here for the whole app. Add a meaning before using a new icon.
 */
const ICONS = {
  back: ChevronLeft,
  /** At the right end of a row that opens another screen. */
  open: ChevronRight,
  error: CircleAlert,
  done: CircleCheck,
  /** The tick in a box the person ticked. */
  check: Check,
  /** What HeroWeight keeps about the player, and the way to a copy of it. */
  yourData: Archive,
  download: Download,
  /** A document to read: the privacy policy, the terms. */
  document: FileText,
  help: LifeBuoy,
  bodyweight: Weight,
  /** HeroWeight Plus. */
  membership: Gem,
  /** What an AI made or makes. */
  ai: Sparkles,
  email: Mail,
  password: KeyRound,
  showPassword: Eye,
  hidePassword: EyeOff,
  profile: UserRound,
  // The way from the profile to the account, privacy and everything else about the app.
  settings: Settings,
  phone: Smartphone,
  computer: Monitor,
  signOut: LogOut,
  delete: Trash2,
  update: CircleArrowUp,
  appVersion: Info,
  server: Server,
  gallery: LayoutGrid,
  add: Plus,
  /** Takes one thing off a list that is still being put together. */
  remove: X,
  edit: Pencil,
  /** Opens what else can be done with the thing it stands on. */
  more: Ellipsis,
  /** Shows what a line stands for. */
  unfold: ChevronDown,
  /** Moves one line of a list a place up or down. */
  moveUp: ChevronUp,
  moveDown: ChevronDown,
  search: Search,
  increase: Plus,
  decrease: Minus,
  /** Saved on this phone, not yet on the backend. */
  notSynced: CloudOff,

  // The tabs. Profile uses `profile` above.
  train: Dumbbell,
  workouts: ClipboardList,
  progress: Trophy,

  // Training. An exercise leads with the icon of what one set of it records.
  exerciseWeights: Dumbbell,
  exerciseBodyweight: PersonStanding,
  exerciseHold: Timer,

  // The game. A quest or a badge leads with the icon of the thing it counts. Where no icon set
  // has a drawing of that thing, it is one of HeroWeight's own (`art/glyphs.ts`).
  xp: Zap,
  /** A reward that waits to be claimed. */
  reward: Gift,
  /** The quests of the day. */
  quests: Target,
  streak: Flame,
  session: Dumbbell,
  countWorkouts: Dumbbell,
  countSets: glyph('sets'),
  countReps: glyph('reps'),
  countHold: Timer,
  countDays: CalendarDays,
  countSkills: glyph('skills'),
  countVolume: Weight,
  countStreak: Flame,
  rank: Medal,
  /** XP that waits for a review. */
  held: Hourglass,
  /** Something to know about how a session was counted. */
  note: Info,
  /** The review queue, for the people who decide what is in it. */
  review: ShieldCheck,
  /** What was decided before: something to look back through. */
  history: Archive,

  // Records.
  /** A personal record: the player's best set of an exercise. */
  personalRecord: Award,
  /** How something developed, as a line over time. */
  chart: ChartLine,
  /** What all of the training comes to, one period next to another. */
  analysis: ChartColumn,
  /** The report of a week: what it came to, written on the Monday after. */
  weeklyReport: CalendarRange,
  /** A leaderboard: players ranked by a set a reviewer has seen. */
  leaderboard: Crown,

  // Moderation.
  /** Where a player's account stands: the sanctions on it. */
  standing: Scale,
  /** Something a reviewer did about a player. */
  sanction: Gavel,
  ban: Ban,
  /** A player's appeal against a sanction. */
  appeal: MessageSquareText,
  /** The players, for the people who review them. */
  players: Users,

  // Operations: how the service itself is doing, for the people who run it.
  operations: Activity,
  /** A scheduled job. */
  job: Clock,
  /** The events one module publishes for another. */
  events: Workflow,
  database: Database,

  // Other players.
  /** The feed: what the people a player follows have done. */
  feed: Newspaper,
  /** What the player was told. */
  notifications: Bell,
  comment: MessageCircle,
  /** Follow a player. */
  follow: UserPlus,
  /** A player the reader follows already. */
  following: UserCheck,
  /** Who may see the player. */
  privacy: Lock,
  /** Put a session on the feed. */
  share: Share2,
  /** Tell a reviewer about a post, a comment or a player. */
  report: Flag,
  // The reactions to a post.
  reactRespect: ThumbsUp,
  reactFire: Flame,
  reactStrong: BicepsFlexed,

  // Video.
  video: Video,
  /** Watch a video. */
  play: Play,
  /** Record a video with the camera. */
  record: Camera,
  /** Pick a video that is already on the phone. */
  pickVideo: Images,

  // Faces.
  /** The player's own picture. */
  picture: ImageIcon,

  // The skills. The two movements lead with what is moved and which way, the two parts of the
  // body with their outline.
  skillPush: glyph('push'),
  skillPull: glyph('pull'),
  skillLegs: glyph('legs'),
  skillCore: glyph('core'),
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
    /**
     * What the row is about: plain data, the player's own things, something that pays out, done,
     * the streak, a record or a leaderboard.
     */
    tone: {
      neutral: 'bg-secondary',
      primary: 'bg-primary-soft',
      xp: 'bg-xp-soft',
      success: 'bg-success-soft',
      streak: 'bg-streak-soft',
      record: 'bg-record-soft',
      danger: 'bg-secondary',
    },
    size: {
      default: '',
      /** A badge in the badges list. */
      md: 'h-11 w-11',
      /** An empty state. */
      lg: 'h-14 w-14',
    },
    /** A disc instead of a square: badges and empty states. */
    round: {
      true: 'rounded-full',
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
      streak: 'text-streak',
      record: 'text-record',
      danger: 'text-destructive',
    },
    size: {
      default: '',
      md: 'h-[22px] w-[22px]',
      lg: 'h-7 w-7',
    },
  },
});

type IconTileProps = VariantProps<typeof tileStyle> & { name: IconName; className?: string };

/** The icon that leads a row or a card, on its tinted square. */
function IconTile({
  name,
  tone = 'neutral',
  size = 'default',
  round = false,
  className,
}: IconTileProps) {
  return (
    <View className={tileStyle({ tone, size, round, class: className })}>
      <AppIcon name={name} className={tileIconStyle({ tone, size })} />
    </View>
  );
}

export { AppIcon, IconTile };
