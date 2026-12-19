import { Link, type Href } from 'expo-router';
import { Pressable, View } from 'react-native';

import { formatCount, formatXpAmount } from '@/lib/format';
import { AppIcon } from '@/ui/app-icon';
import { Text } from '@/ui/text';

import { Halo } from './reward';

type ClaimBannerProps = {
  /** How many rewards wait. */
  count: number;
  /** What they pay together. */
  xp: number;
  /** The screen they are claimed on. */
  href: Href;
};

/**
 * The call to claim: a solid `xp` bar with a breathing halo, the loudest thing on the Train screen
 * for as long as a reward waits, and gone when none does. It is the one thing that glows there.
 */
function ClaimBanner({ count, xp, href }: ClaimBannerProps) {
  return (
    <View className="relative">
      <Halo level="earned" breathing />
      <Link href={href} asChild>
        <Pressable
          accessibilityRole="link"
          accessibilityLabel={`${formatCount(count, 'reward')} to claim, ${formatXpAmount(xp)}`}
          className="active:opacity-80">
          <View className="min-h-[72px] flex-row items-center gap-3 rounded-lg bg-xp px-4 py-3">
            <View className="h-11 w-11 items-center justify-center rounded-full bg-xp-foreground">
              <AppIcon name="reward" className="h-6 w-6 text-xp" />
            </View>
            <View className="min-w-0 flex-1 gap-0.5">
              <Text variant="heading" className="text-xp-foreground">
                {formatCount(count, 'reward')} to claim
              </Text>
              <Text variant="muted" className="font-semibold text-xp-foreground tabular-nums">
                {formatXpAmount(xp)} waiting for you
              </Text>
            </View>
            <View className="h-9 items-center justify-center rounded-full bg-xp-foreground px-4">
              <Text variant="strong" className="font-extrabold text-xp">
                Claim
              </Text>
            </View>
          </View>
        </Pressable>
      </Link>
    </View>
  );
}

export { ClaimBanner };
