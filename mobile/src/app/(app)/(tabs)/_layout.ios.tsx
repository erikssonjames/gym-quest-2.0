import { NativeTabs } from 'expo-router/native-tabs';
import type { ComponentProps } from 'react';
import { useCSSVariable } from 'uniwind';

import { TABS, useTabMarks, type TabRoute } from '@/navigation/tabs';
import { unreadLabel } from '@/ui/unread';

type SystemSymbol = Extract<
  ComponentProps<typeof NativeTabs.Trigger.Icon>,
  { sf?: unknown }
>['sf'];

/** The system's own drawing of each tab: an outline, and filled in on the tab that is open. */
const SYMBOLS: Record<TabRoute, SystemSymbol> = {
  index: { default: 'dumbbell', selected: 'dumbbell.fill' },
  workouts: { default: 'list.bullet.clipboard', selected: 'list.bullet.clipboard.fill' },
  feed: { default: 'newspaper', selected: 'newspaper.fill' },
  progress: { default: 'trophy', selected: 'trophy.fill' },
  profile: { default: 'person', selected: 'person.fill' },
};

/**
 * The tab bar on an iPhone: the system's own, which is Liquid Glass from iOS 26 and a plain bar
 * before it. The system decides its height, its background and the colour of a tab that is not
 * open, so that it can be read over whatever scrolls behind it; the open tab is `primary`.
 *
 * The marks are the system's badges. They have one colour, also for rewards, and an empty badge is
 * the dot. `Screen` keeps its own distance to the edges, and inside a tab the safe area already
 * includes the bar, so the system must not add the same distance again.
 */
export default function TabsLayout() {
  const marks = useTabMarks();
  const primary = useCSSVariable('--color-primary');

  return (
    <NativeTabs tintColor={typeof primary === 'string' ? primary : undefined}>
      {TABS.map(({ route, title }) => {
        const mark = marks[route];
        return (
          <NativeTabs.Trigger
            key={route}
            name={route}
            disableAutomaticContentInsets
            accessibilityLabel={mark ? `${title}, ${mark.spoken}` : undefined}>
            <NativeTabs.Trigger.Label>{title}</NativeTabs.Trigger.Label>
            <NativeTabs.Trigger.Icon sf={SYMBOLS[route]} />
            {mark && (
              <NativeTabs.Trigger.Badge>
                {mark.count ? unreadLabel(mark.count) : undefined}
              </NativeTabs.Trigger.Badge>
            )}
          </NativeTabs.Trigger>
        );
      })}
    </NativeTabs>
  );
}
