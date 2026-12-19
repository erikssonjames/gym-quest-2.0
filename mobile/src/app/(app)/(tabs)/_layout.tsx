import { Tabs } from 'expo-router/js-tabs';
import { View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useCSSVariable } from 'uniwind';

import { formatCount } from '@/lib/format';
import { iconFor, type IconName } from '@/ui/app-icon';
import { UnreadCount, UnreadDot } from '@/ui/unread';
import { useUnread } from '@/unread/use-unread';

/** The five main areas. Feed sits in the middle, between what the player does and what it earned them. */
const TABS: { route: string; title: string; icon: IconName }[] = [
  { route: 'index', title: 'Train', icon: 'train' },
  { route: 'workouts', title: 'Workouts', icon: 'workouts' },
  { route: 'feed', title: 'Feed', icon: 'feed' },
  { route: 'progress', title: 'Progress', icon: 'progress' },
  { route: 'profile', title: 'Profile', icon: 'profile' },
];

/** Room for a 24px icon above an 11px label. The home indicator's inset is added below it. */
const BAR_HEIGHT = 56;

/**
 * The tab bar. Its fill and top edge come from the navigation theme set in the root layout
 * (`surface` and `border`); the active tab is `primary` and the others `textMuted`. Every screen in
 * a tab hides the navigator's header and starts with its own `ScreenHeader`. A tab with something
 * the player has not seen carries a mark: a number for what waits for them, a dot for what is new.
 */
export default function TabsLayout() {
  const insets = useSafeAreaInsets();
  const marks = useMarks();
  const [active, inactive] = useCSSVariable(['--color-primary', '--color-muted-foreground']);
  const colour = (value: string | number | undefined) =>
    typeof value === 'string' ? value : undefined;

  return (
    <Tabs
      screenOptions={{
        headerShown: false,
        tabBarActiveTintColor: colour(active),
        tabBarInactiveTintColor: colour(inactive),
        tabBarLabelPosition: 'below-icon',
        tabBarLabelStyle: { fontSize: 11, lineHeight: 14, fontWeight: '600' },
        tabBarStyle: { height: BAR_HEIGHT + insets.bottom },
      }}>
      {TABS.map((tab) => {
        const Drawing = iconFor(tab.icon);
        const mark = marks[tab.route];
        return (
          <Tabs.Screen
            key={tab.route}
            name={tab.route}
            options={{
              title: tab.title,
              tabBarAccessibilityLabel: mark ? `${tab.title}, ${mark.spoken}` : undefined,
              tabBarIcon: ({ color }) => (
                <View>
                  <Drawing color={color as string} size={24} />
                  {mark?.count ? (
                    <UnreadCount
                      count={mark.count}
                      tone={mark.reward ? 'xp' : 'unread'}
                      className="absolute -right-2.5 -top-1.5 border-2 border-card h-[20px] min-w-[20px]"
                    />
                  ) : (
                    mark && <UnreadDot className="absolute -right-1 -top-1 border-2 border-card h-3 w-3" />
                  )}
                </View>
              ),
            }}
          />
        );
      })}
    </Tabs>
  );
}

type Mark = {
  /** How many things wait. Left out for something that is only new. */
  count?: number;
  /** What waits is a reward. */
  reward?: boolean;
  /** The same for a screen reader. */
  spoken: string;
};

/** The mark on each tab, by its route. A tab without one has nothing new. */
function useMarks(): Record<string, Mark | undefined> {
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
