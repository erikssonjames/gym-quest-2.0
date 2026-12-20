import type { Href } from 'expo-router';

import { formatFullDate } from '@/lib/format';
import type { IconName } from '@/ui/app-icon';

import type { Membership } from './api';

type Feature = {
  icon: IconName;
  title: string;
  line: string;
  /** Whether it is in this build. What is not says so on the screen, and promises no date. */
  ready: boolean;
  /** Where a member finds it. */
  href?: Href;
};

/**
 * What HeroWeight Plus contains. Only new tools and looks go on this list: nothing that was free
 * before, and nothing that decides the game (`docs/decisions/0046`).
 */
export const PLUS_FEATURES: Feature[] = [
  {
    icon: 'ai',
    title: 'Build workouts with AI',
    line: 'Say what you want to train and how long you have, and get a workout to edit and save.',
    ready: true,
    href: '/plan/build',
  },
  {
    icon: 'chart',
    title: 'Exercise history',
    line: 'See how each exercise has developed, session by session.',
    ready: true,
    href: '/records',
  },
  {
    icon: 'picture',
    title: 'Supporter looks',
    line: 'Avatars and level card styles of your own.',
    ready: false,
  },
];

/** How a player stands with Plus, as one line under its name. Nothing for one who never had it. */
export function membershipLine(membership: Membership): string | undefined {
  if (!membership.until) {
    return undefined;
  }
  const day = formatFullDate(membership.until);
  return membership.active ? `Until ${day}` : `Ended ${day}`;
}

/**
 * The end an admin sets when giving this many days: counted from the end there is when Plus is
 * running, so that giving more never takes anything away.
 */
export function extendedBy(days: number, membership: Membership, now: Date = new Date()): Date {
  const end = new Date(membership.active && membership.until ? membership.until : now);
  end.setDate(end.getDate() + days);
  return end;
}
