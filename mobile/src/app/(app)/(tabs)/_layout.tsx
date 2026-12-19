import { Tabs } from 'expo-router/js-tabs';
import { View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useCSSVariable } from 'uniwind';

import { TABS, useTabMarks } from '@/navigation/tabs';
import { iconFor } from '@/ui/app-icon';
import { UnreadCount, UnreadDot } from '@/ui/unread';

/** Room for a 24px icon above an 11px label. The home indicator's inset is added below it. */
const BAR_HEIGHT = 56;

/**
 * The tab bar on Android and in the browser; an iPhone has the system's own (`_layout.ios.tsx`).
 * Its fill and top edge come from the navigation theme set in the root layout (`surface` and
 * `border`); the active tab is `primary` and the others `textMuted`. Every screen in a tab hides
 * the navigator's header and starts with its own `ScreenHeader`. A tab with something the player
 * has not seen carries a mark: a number for what waits for them, a dot for what is new.
 */
export default function TabsLayout() {
  const insets = useSafeAreaInsets();
  const marks = useTabMarks();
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
