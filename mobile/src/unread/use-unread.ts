import { useEffect } from 'react';

import { useMe } from '@/auth/api';
import { useSanctions } from '@/moderation/api';
import { useUnreadNotifications } from '@/notifications/api';
import { useProgression } from '@/progression/api';
import { useBadges, useQuests } from '@/quests/api';
import { readyCount } from '@/quests/labels';
import { useRecords } from '@/records/api';
import { useLatestPosts, useSocialSettings } from '@/social/api';

import { feedNews, progressMark, progressNews, standingMark, standingNews } from './news';
import { markSeen, useSeen } from './seen';

/** How far the player has come, as the mark the Progress screen leaves. */
export function useProgressMark(): string | undefined {
  const progression = useProgression();
  const badges = useBadges();
  const records = useRecords();
  return progression.data
    ? progressMark({ progression: progression.data, badges: badges.data, records: records.data })
    : undefined;
}

/** Whether something was decided about the account that the player has not read. */
export function useStandingNews(): boolean {
  const seen = useSeen('standing', useMe().data?.id);
  const sanctions = useSanctions();
  return (
    seen !== undefined &&
    sanctions.data !== undefined &&
    standingNews(seen, standingMark(sanctions.data))
  );
}

/**
 * What waits behind each tab: rewards to claim on Train, what the player was told and new posts on
 * Feed, what went up on Progress, and a decision about the account on Profile. A number is things
 * that want something from the player; everything else is just new.
 */
export function useUnread() {
  const userId = useMe().data?.id;
  const quests = useQuests();
  const notifications = useUnreadNotifications();
  const settings = useSocialSettings();
  const posts = useLatestPosts();
  const feedSeen = useSeen('feed', userId);
  const progressSeen = useSeen('progress', userId);
  const progress = useProgressMark();
  const standing = useStandingNews();

  // The first time there is nothing to compare with: where the player is now is where it starts.
  useEffect(() => {
    if (userId && progressSeen === null && progress !== undefined) {
      markSeen('progress', userId, progress);
    }
  }, [progress, progressSeen, userId]);

  return {
    rewards: quests.data ? readyCount(quests.data) : 0,
    told: notifications + (settings.data?.followRequests ?? 0),
    posts:
      feedSeen !== undefined && posts.data !== undefined && feedNews(feedSeen, posts.data.posts),
    progress:
      progressSeen !== undefined && progress !== undefined && progressNews(progressSeen, progress),
    standing,
  };
}
