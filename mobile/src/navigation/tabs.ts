import { formatCount } from '@/lib/format';
import type { IconName } from '@/ui/app-icon';
import { useUnread } from '@/unread/use-unread';

type Tab = { route: string; title: string; icon: IconName };

/**
 * The five main areas. Feed sits in the middle, between what the player does and what it earned
 * them. An iPhone draws its own tab bar (`(tabs)/_layout.ios.tsx`) and everything else the app's
 * (`(tabs)/_layout.tsx`); what is on the bar is the same, and comes from here.
 */
export const TABS = [
  { route: 'index', title: 'Train', icon: 'train' },
  { route: 'workouts', title: 'Workouts', icon: 'workouts' },
  { route: 'feed', title: 'Feed', icon: 'feed' },
  { route: 'progress', title: 'Progress', icon: 'progress' },
  { route: 'profile', title: 'Profile', icon: 'profile' },
] as const satisfies readonly Tab[];

export type TabRoute = (typeof TABS)[number]['route'];

type TabMark = {
  /** How many things wait. Left out for something that is only new. */
  count?: number;
  /** What waits is a reward. */
  reward?: boolean;
  /** The same for a screen reader. */
  spoken: string;
};

/** The mark on each tab, by its route. A tab without one has nothing new. */
export function useTabMarks(): Partial<Record<TabRoute, TabMark>> {
  const unread = useUnread();
  return {
    index:
      unread.rewards > 0
        ? { count: unread.rewards, reward: true, spoken: `${formatCount(unread.rewards, 'reward')} to claim` }
        : undefined,
    feed:
      unread.told > 0
        ? { count: unread.told, spoken: `${formatCount(unread.told, 'thing')} to read` }
        : unread.posts
          ? { spoken: 'new posts' }
          : undefined,
    progress: unread.progress ? { spoken: 'new progress' } : undefined,
    profile: unread.standing ? { spoken: 'something to read about your account' } : undefined,
  };
}
