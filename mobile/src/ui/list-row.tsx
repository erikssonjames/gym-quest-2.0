import { Link, type Href } from 'expo-router';
import { Pressable, View } from 'react-native';

import { AppIcon } from '@/ui/app-icon';
import { Text } from '@/ui/text';

type ListRowProps = {
  /** The row's icon tile. One per row, always first. */
  leading?: React.ReactNode;
  title: string;
  /** How many lines the title may take. One, unless the title is a sentence. */
  titleLines?: number;
  /** The title steps back too: the row is about something that is not the player's yet. */
  quiet?: boolean;
  /** One line of metadata under the title. */
  subtitle?: string;
  /** Something other than a line of text under the title, such as a bar with its numbers. */
  children?: React.ReactNode;
  /** The one thing at the right end: a chip, an amount, a button. */
  trailing?: React.ReactNode;
  /** Makes the whole row open another screen. It then ends in a chevron unless `trailing` is set. */
  href?: Href;
  /** Makes the whole row a button, for a list to pick from. Not together with `href`. */
  onPress?: () => void;
};

/**
 * One line of a list card: an icon tile, a title, a line of metadata and one thing on the right.
 * At least 64px tall. Rows share a `Card size="flush"` and are split by `Divider`s.
 */
function ListRow({
  leading,
  title,
  titleLines = 1,
  quiet = false,
  subtitle,
  children,
  trailing,
  href,
  onPress,
}: ListRowProps) {
  const row = (
    <View className="min-h-16 flex-row items-center gap-3 px-4 py-3">
      {leading}
      <View className="min-w-0 flex-1 gap-0.5">
        <Text
          variant="strong"
          className={quiet ? 'text-muted-foreground' : undefined}
          numberOfLines={titleLines}>
          {title}
        </Text>
        {subtitle && <Text variant="muted">{subtitle}</Text>}
        {children}
      </View>
      {trailing ?? (href && <AppIcon name="open" size="lg" className="text-muted-foreground" />)}
    </View>
  );

  if (onPress) {
    return (
      <Pressable accessibilityRole="button" onPress={onPress} className="active:opacity-80">
        {row}
      </Pressable>
    );
  }
  if (!href) {
    return row;
  }
  return (
    <Link href={href} asChild>
      <Pressable accessibilityRole="link" className="active:opacity-80">
        {row}
      </Pressable>
    </Link>
  );
}

/** A big number above its label. Put two or three in a row; never one alone. */
function Stat({ value, label }: { value: string; label: string }) {
  return (
    <View className="flex-1 gap-0.5">
      <Text variant="stat">{value}</Text>
      <Text variant="label">{label}</Text>
    </View>
  );
}

export { ListRow, Stat };
