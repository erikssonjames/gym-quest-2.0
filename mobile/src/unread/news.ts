import type { Sanction } from '@/moderation/api';
import type { Progression } from '@/progression/api';
import type { Badge } from '@/quests/api';
import type { ExerciseRecords } from '@/records/api';
import type { Post } from '@/social/api';

/**
 * What counts as new in each part of the app. A screen that was opened leaves a mark of what was on
 * it then (`seen.ts`); what is there now is compared with that mark. `null` is a part that was
 * never opened on this phone.
 */

/** The newest post on the feed. Ids of posts are in order of time. */
export function feedMark(posts: Post[]): string | undefined {
  return posts.reduce<string | undefined>(
    (newest, post) => (newest === undefined || post.id > newest ? post.id : newest),
    undefined
  );
}

/** Whether somebody else posted something since. The player knows of their own posts. */
export function feedNews(seen: string | null, posts: Post[]): boolean {
  return posts.some((post) => !post.mine && (seen === null || post.id > seen));
}

type ProgressMark = { level?: number; skills?: number; tiers?: number; record?: string };

/** How far the player has come: their level, their skills, their badge tiers and their latest record. */
export function progressMark(now: {
  progression?: Progression;
  badges?: Badge[];
  records?: ExerciseRecords[];
}): string {
  const dates = now.records?.flatMap(({ records }) => records.map((record) => record.achievedAt));
  const mark: ProgressMark = {
    level: now.progression?.level,
    skills: now.progression?.totalLevel,
    tiers: now.badges?.reduce((sum, badge) => sum + badge.tier, 0),
    // The same instant can be written with more or fewer decimals, so it is compared as a time.
    record: dates?.length
      ? new Date(Math.max(...dates.map((date) => Date.parse(date)))).toISOString()
      : undefined,
  };
  return JSON.stringify(mark);
}

/**
 * Whether any of it went up since. Going down, as after a deleted workout, is no news, and neither
 * is an answer that has not arrived. Nor is everything there was before the app kept marks.
 */
export function progressNews(seen: string | null, now: string): boolean {
  if (seen === null) {
    return false;
  }
  const before = JSON.parse(seen) as ProgressMark;
  const after = JSON.parse(now) as ProgressMark;
  const rose = (one?: number | string, other?: number | string) =>
    one !== undefined && other !== undefined && other > one;
  return (
    rose(before.level, after.level) ||
    rose(before.skills, after.skills) ||
    rose(before.tiers, after.tiers) ||
    rose(before.record, after.record)
  );
}

/** What was decided about the account: each sanction, whether it was lifted, how its appeal ended. */
export function standingMark(sanctions: Sanction[]): string {
  return sanctions
    .map((sanction) => {
      const { appeal } = sanction;
      // The player's own appeal is nothing new to them. The answer to it is.
      const answer = appeal && appeal.status !== 'OPEN' ? appeal.status : '';
      return `${sanction.id}:${sanction.liftedAt ? 'LIFTED' : ''}:${answer}`;
    })
    .join(' ');
}

/** Whether something was decided that the player has not read. */
export function standingNews(seen: string | null, now: string): boolean {
  const read = new Set((seen ?? '').split(' '));
  return now !== '' && now.split(' ').some((decision) => !read.has(decision));
}
