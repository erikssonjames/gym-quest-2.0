import type { Href } from 'expo-router';

import { formatCount, formatDay, formatNumber, joinMeta } from '@/lib/format';
import type { IconName } from '@/ui/app-icon';

import type {
  PlayerCard,
  PlayerPage,
  Post,
  PostKind,
  ReactionKind,
  Relation,
  ReportReason,
  SharedWorkout,
} from './api';

/** The name a player is shown by. One who has not picked a name yet is listed as a player. */
export function playerName(player: { username?: string }): string {
  return player.username ? `@${player.username}` : 'A player';
}

/** The line under a player's name: `Level 12 · Bronze`. */
export function playerStanding(player: { level: number; rankName: string }): string {
  return joinMeta(`Level ${formatNumber(player.level)}`, player.rankName);
}

const POST_ICON: Record<PostKind, IconName> = {
  WORKOUT: 'session',
  LEVEL: 'rank',
  REWARD: 'xp',
  RECORD: 'personalRecord',
  LEADERBOARD: 'leaderboard',
};

const POST_TONE: Record<PostKind, 'xp' | 'primary' | 'record'> = {
  WORKOUT: 'primary',
  LEVEL: 'xp',
  REWARD: 'xp',
  RECORD: 'record',
  LEADERBOARD: 'record',
};

/** What stands in front of a post: every kind has an icon and a colour it is told by. */
export function postIcon(kind: PostKind): { name: IconName; tone: 'xp' | 'primary' | 'record' } {
  return { name: POST_ICON[kind], tone: POST_TONE[kind] };
}

// How the backend writes a shared session: `50 min, 24 sets, 10,560 kg lifted`, then a line per
// exercise, `Bench Press, 6 sets`, and `and 2 more exercises` after a long one.
const TOTALS = /^([\d,]+) min, ([\d,]+) sets?(?:, ([\d,]+) kg lifted)?$/;
const EXERCISE = /^(.+), ([\d,]+) sets?$/;
const MORE = /^and ([\d,]+) more/;
const whole = (digits: string) => Number(digits.replace(/,/g, ''));

/**
 * The session of a post in numbers. The backend sends them, except for a post from before it did:
 * there they are read back out of its sentences. `undefined` when those say something else; the
 * post then shows its sentences as they are.
 */
export function sharedWorkout(post: Post): SharedWorkout | undefined {
  if (post.workout) {
    return post.workout;
  }
  const totals = post.kind === 'WORKOUT' ? TOTALS.exec(post.lines[0] ?? '') : null;
  if (!totals) {
    return undefined;
  }
  const exercises: SharedWorkout['exercises'] = [];
  let moreExercises = 0;
  for (const line of post.lines.slice(1)) {
    const more = MORE.exec(line);
    const exercise = EXERCISE.exec(line);
    if (more) {
      moreExercises = whole(more[1]);
    } else if (exercise) {
      exercises.push({ name: exercise[1], sets: whole(exercise[2]) });
    } else {
      return undefined;
    }
  }
  return {
    minutes: whole(totals[1]),
    sets: whole(totals[2]),
    volumeKg: totals[3] ? whole(totals[3]) : undefined,
    exercises,
    moreExercises,
  };
}

/**
 * A line of a post about records in its parts: `Bench Press: 70 kg for 8 reps, up from 60 kg` is
 * the exercise, what was done and what it beat. A line written another way is all title.
 */
export function recordLine(line: string): { title: string; amount?: string; before?: string } {
  const parts = /^(.+?): (.+?)(?:, (up from .+))?$/.exec(line);
  return parts ? { title: parts[1], amount: parts[2], before: parts[3] } : { title: line };
}

/** The line under the author of a post: their level and rank, and the day it happened. */
export function postByline(post: Post, now: Date = new Date()): string {
  return joinMeta(playerStanding(post.author), formatDay(post.occurredAt, now));
}

/** Where a post leads besides itself: a leaderboard's video for a place on one. */
export function postLink(post: Post): { label: string; href: Href } | undefined {
  if (post.kind === 'LEADERBOARD' && post.boardId && post.submissionId) {
    return {
      label: 'Watch the video',
      href: {
        pathname: '/record-video',
        params: { board: post.boardId, submission: post.submissionId, player: post.author.id },
      },
    };
  }
  if (post.kind === 'WORKOUT' && post.workoutId) {
    return {
      label: 'Open the session',
      href: { pathname: '/sessions/[id]', params: { id: post.workoutId } },
    };
  }
  return undefined;
}

/** The reactions, in the order they are offered, each with its icon and what a screen reader says. */
export const REACTIONS: { kind: ReactionKind; icon: IconName; label: string }[] = [
  { kind: 'RESPECT', icon: 'reactRespect', label: 'Respect' },
  { kind: 'FIRE', icon: 'reactFire', label: 'Fire' },
  { kind: 'STRONG', icon: 'reactStrong', label: 'Strong' },
];

/** How many reactions of one kind a post has. */
export function reactionCount(post: Post, kind: ReactionKind): number {
  return post.reactions.find((reaction) => reaction.kind === kind)?.count ?? 0;
}

export function commentCount(count: number): string {
  return count === 0 ? 'Comment' : formatCount(count, 'comment');
}

/** What the follow button says and does, by how the reader stands to the player. */
export function followAction(relation: Relation): { label: string; following: boolean } {
  switch (relation) {
    case 'FOLLOWING':
      return { label: 'Following', following: true };
    case 'REQUESTED':
      return { label: 'Requested', following: true };
    default:
      return { label: 'Follow', following: false };
  }
}

/** What a player's page says in the place of their posts when the reader may not read them. */
export function hiddenReason(page: PlayerPage): string | undefined {
  if (page.visible) {
    return undefined;
  }
  if (page.blocked) {
    return 'You have blocked this player. Neither of you sees the other.';
  }
  return page.relation === 'REQUESTED'
    ? 'This account is private. Your request to follow it is waiting.'
    : 'This account is private. Follow it to see its posts.';
}

/** The line under a player in a list of players. */
export function cardDetail(card: PlayerCard): string {
  return joinMeta(
    playerStanding(card),
    card.me ? 'You' : card.relation === 'FOLLOWING' ? 'Following' : card.relation === 'REQUESTED' && 'Requested'
  );
}

/** Why something is reported, in the order the reasons are offered. */
export const REPORT_REASONS: { value: ReportReason; label: string }[] = [
  { value: 'SPAM', label: 'Spam' },
  { value: 'HARASSMENT', label: 'Harassment' },
  { value: 'CHEATING', label: 'Cheating' },
  { value: 'INAPPROPRIATE', label: 'Inappropriate' },
  { value: 'OTHER', label: 'Something else' },
];
