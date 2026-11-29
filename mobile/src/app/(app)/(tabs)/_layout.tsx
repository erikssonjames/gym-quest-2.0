import { Tabs } from 'expo-router/js-tabs';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useCSSVariable } from 'uniwind';

import { iconFor, type IconName } from '@/ui/app-icon';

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
 * a tab hides the navigator's header and starts with its own `ScreenHeader`.
 */
export default function TabsLayout() {
  const insets = useSafeAreaInsets();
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
        return (
          <Tabs.Screen
            key={tab.route}
            name={tab.route}
            options={{
              title: tab.title,
              tabBarIcon: ({ color }) => <Drawing color={color as string} size={24} />,
            }}
          />
        );
      })}
    </Tabs>
  );
}
