import type { Href } from 'expo-router';

import type { IconName } from '@/ui/app-icon';

import type { Notification, NotificationSettings } from './api';

const ICON: Record<Notification['kind'], IconName> = {
  FOLLOW_REQUEST: 'follow',
  NEW_FOLLOWER: 'follow',
  FOLLOW_ACCEPTED: 'following',
  REACTION: 'reactRespect',
  COMMENT: 'comment',
  BADGE: 'xp',
  REVIEW: 'review',
  SANCTION: 'standing',
  WEEKLY_REPORT: 'weeklyReport',
};

export function notificationIcon(kind: Notification['kind']): IconName {
  return ICON[kind];
}

/**
 * The screen a notification leads to, or undefined when it names something the app has no screen
 * for. Also used for a push that was tapped, which carries the same two values.
 */
export function notificationHref(target: string, targetId: string | undefined): Href | undefined {
  switch (target) {
    case 'POST':
      return targetId ? { pathname: '/posts/[id]', params: { id: targetId } } : undefined;
    case 'PLAYER':
      return targetId ? { pathname: '/players/[id]', params: { id: targetId } } : undefined;
    case 'SESSION':
      return targetId ? { pathname: '/sessions/[id]', params: { id: targetId } } : undefined;
    case 'FOLLOW_REQUESTS':
      return '/follow-requests';
    case 'BADGES':
      return '/progress';
    case 'QUESTS':
      return '/quests';
    case 'LEADERBOARDS':
      return '/leaderboards';
    case 'STANDING':
      return '/standing';
    case 'WEEKLY_REPORT':
      return targetId ? { pathname: '/reports/[id]', params: { id: targetId } } : '/reports';
    default:
      return undefined;
  }
}

/** The groups a player switches the push of on and off, in the order they are listed. */
export const PUSH_GROUPS: { key: keyof NotificationSettings; title: string; detail: string }[] = [
  { key: 'follows', title: 'Followers', detail: 'Somebody follows you, or asks to' },
  { key: 'reactions', title: 'Reactions', detail: 'Somebody reacts to a post of yours' },
  { key: 'comments', title: 'Comments', detail: 'Somebody comments on a post of yours' },
  { key: 'rewards', title: 'Badges', detail: 'You reach a tier of a badge' },
  { key: 'reviews', title: 'Reviews', detail: 'A reviewer decides about something of yours' },
  { key: 'reports', title: 'Weekly reports', detail: 'The report of a week you trained is ready' },
];
