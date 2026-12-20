import type { Href } from 'expo-router';

import { formatFullDate } from '@/lib/format';
import type { IconName } from '@/ui/app-icon';

import type { Membership } from './api';

export type Tier = NonNullable<Membership['tier']>;

type Feature = {
  icon: IconName;
  title: string;
  line: string;
  /** Whether it is in this build. What is not says so on the screen, and promises no date. */
  ready: boolean;
  /** Where somebody who has it finds it. */
  href?: Href;
};

/** How many workouts built with AI come with a tier, every 30 days. The backend counts them. */
export const AI_WORKOUTS = { PLUS: 10, MAX: 30 } as const;

/**
 * What HeroWeight Plus contains, from the smallest tier to the largest. Each has everything of the one
 * before it and what is listed here (`docs/decisions/0049`). Only new tools and looks go on this list:
 * nothing that was free before, and nothing that decides the game (`docs/decisions/0046`).
 */
export const TIERS: { tier: Tier; name: string; line: string; features: Feature[] }[] = [
  {
    tier: 'LITE',
    name: 'Plus Lite',
    line: 'See how far you have come.',
    features: [
      {
        icon: 'chart',
        title: 'Exercise history',
        line: 'See how each exercise has developed, session by session.',
        ready: true,
        href: '/records',
      },
      {
        icon: 'picture',
        title: 'Supporter avatars',
        line: 'Pictures only supporters can wear.',
        ready: true,
        href: '/picture',
      },
    ],
  },
  {
    tier: 'PLUS',
    name: 'Plus',
    line: 'Everything in Plus Lite, and help with what to train next.',
    features: [
      {
        icon: 'ai',
        title: `${AI_WORKOUTS.PLUS} workouts built with AI`,
        line: 'Every 30 days. Say what you want to train and how long you have, then edit and save.',
        ready: true,
        href: '/plan/build',
      },
      {
        icon: 'picture',
        title: 'Level card styles',
        line: 'A look of your own for your level card.',
        ready: true,
        href: '/picture',
      },
    ],
  },
  {
    tier: 'MAX',
    name: 'Plus Max',
    line: 'Everything in Plus, with a new workout every day.',
    features: [
      {
        icon: 'ai',
        title: `${AI_WORKOUTS.MAX} workouts built with AI`,
        line: `Every 30 days, instead of ${AI_WORKOUTS.PLUS}.`,
        ready: true,
        href: '/plan/build',
      },
    ],
  },
];

/** What a tier is called. An answer the phone kept from before there were tiers has none. */
export function tierName(tier: Tier | undefined): string {
  return TIERS.find((one) => one.tier === tier)?.name ?? 'Plus';
}

/** Whether what comes with a tier is the player's right now. */
export function includes(membership: Membership, tier: Tier): boolean {
  const place = (one: Tier | undefined) => TIERS.findIndex((other) => other.tier === one);
  return membership.active && place(membership.tier) >= place(tier);
}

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
