import { View } from 'react-native';

import { formatNumber } from '@/lib/format';
import { Text } from '@/ui/text';

/**
 * The marks on something the player has not seen yet. A count is for things that each want
 * something (a reward to claim, a notification to read); a dot only says that there is something
 * new. Both are small discs on the corner of an icon, or at the end of a row.
 */

type UnreadCountProps = {
  count: number;
  /** A count of rewards takes the colour of a reward. Anything else that is unread is `unread`. */
  tone?: 'unread' | 'xp';
  className?: string;
};

/** More than this is not worth reading exactly, and does not fit on an icon. */
const MOST = 9;

/** A count as it is written on a mark. */
function unreadLabel(count: number): string {
  return count > MOST ? `${formatNumber(MOST)}+` : formatNumber(count);
}

function UnreadCount({ count, tone = 'unread', className = '' }: UnreadCountProps) {
  if (count <= 0) {
    return null;
  }
  return (
    <View
      className={`h-[18px] min-w-[18px] items-center justify-center rounded-full px-1 ${tone === 'xp' ? 'bg-xp' : 'bg-unread'} ${className}`}>
      <Text
        variant="label"
        className={`text-[11px] leading-[14px] tracking-normal tabular-nums ${tone === 'xp' ? 'text-xp-foreground' : 'text-unread-foreground'}`}>
        {unreadLabel(count)}
      </Text>
    </View>
  );
}

function UnreadDot({ className = '' }: { className?: string }) {
  return <View className={`h-2.5 w-2.5 rounded-full bg-unread ${className}`} />;
}

export { UnreadCount, UnreadDot, unreadLabel };
