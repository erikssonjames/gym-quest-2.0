import type { Href } from 'expo-router';

import { formatFullDate } from '@/lib/format';
import type { IconName } from '@/ui/app-icon';

import type { Membership } from './api';

export type Tier = NonNullable<Membership['tier']>;

type Feature = {
  /** What it is. A larger tier with more of the same has it under the same name. */
  id: 'history' | 'analysis' | 'reports' | 'avatars' | 'ai' | 'cards';
  icon: IconName;
  title: string;
  line: string;
  /** Whether it is in this build. What is not says so on the screen, and promises no date. */
  ready: boolean;
  /** Where somebody who has it finds it. */
  href?: Href;
};

/**
 * How many workouts built with AI somebody can have: without Plus ever, with a tier every 30 days and
 * counted apart from the free ones. The backend counts them.
 */
export const AI_WORKOUTS = { FREE: 3, PLUS: 15, MAX: 30 } as const;

/** How many days back the charts of an exercise go without Plus. The backend cuts them off. */
export const FREE_CHART_DAYS = 90;

/** What everybody has. It is here to be compared with Plus, and nothing on it ever moves there. */
export const FREE: Pick<Feature, 'icon' | 'title' | 'line'>[] = [
  {
    icon: 'train',
    title: 'All of your training',
    line: 'Workouts, plans and personal records, as many as you like.',
  },
  {
    icon: 'chart',
    title: `Charts of the last ${FREE_CHART_DAYS} days`,
    line: 'How each exercise goes, with every session behind it however old.',
  },
  {
    icon: 'weeklyReport',
    title: 'A report of every week',
    line: 'What each week you trained came to, on the Monday after.',
  },
  {
    icon: 'quests',
    title: 'The whole game',
    line: 'XP, ranks, quests, badges, leaderboards and the feed.',
  },
  {
    icon: 'ai',
    title: `${AI_WORKOUTS.FREE} workouts built with AI`,
    line: 'In total, to see if it is for you.',
  },
];

/** The one tier that is on offer. The others are only given, and go on working (`docs/decisions/0051`). */
export const OFFERED: Tier = 'PLUS';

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
        id: 'history',
        icon: 'chart',
        title: 'Charts of all time',
        line: 'See how each exercise has developed since your first session.',
        ready: true,
        href: '/records',
      },
      {
        id: 'analysis',
        icon: 'analysis',
        title: 'Training analysis',
        line: 'Compare any two periods, see which muscles you trained, and where an exercise is going.',
        ready: true,
        href: '/analysis',
      },
      {
        id: 'reports',
        icon: 'weeklyReport',
        title: 'Weeks compared',
        line: 'Each weekly report next to the week before and your average, with your strongest improvements and what is closest.',
        ready: true,
        href: '/reports',
      },
      {
        id: 'avatars',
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
    line: 'See how far you have come, and get help with what to train next.',
    features: [
      {
        id: 'ai',
        icon: 'ai',
        title: `${AI_WORKOUTS.PLUS} workouts built with AI`,
        line: 'Every 30 days. Say what you want to train and how long you have, then edit and save.',
        ready: true,
        href: '/plan/build',
      },
      {
        id: 'cards',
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
        id: 'ai',
        icon: 'ai',
        title: `${AI_WORKOUTS.MAX} workouts built with AI`,
        line: `Every 30 days, instead of ${AI_WORKOUTS.PLUS}.`,
        ready: true,
        href: '/plan/build',
      },
    ],
  },
];

/**
 * Everything that comes with a tier, what it has from the smaller ones too, with the tier it starts
 * at. Of two numbers of workouts built with AI, the larger tier's counts.
 */
export function featuresOf(tier: Tier): (Feature & { from: Tier })[] {
  const features = new Map<Feature['id'], Feature & { from: Tier }>();
  for (const one of TIERS.slice(0, TIERS.findIndex((other) => other.tier === tier) + 1)) {
    for (const feature of one.features) {
      features.set(feature.id, { ...feature, from: one.tier });
    }
  }
  return [...features.values()];
}

/** The tiers a player is shown: the one they have, and the one on offer unless theirs is larger. */
export function tiersShownTo(membership: Membership): (typeof TIERS)[number][] {
  return TIERS.filter(({ tier }) =>
    membership.active && tier === membership.tier
      ? true
      : tier === OFFERED && !includes(membership, OFFERED)
  );
}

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
