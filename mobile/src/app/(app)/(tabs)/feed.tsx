import { Link, useIsFocused } from 'expo-router';
import { useEffect } from 'react';

import { useMe } from '@/auth/api';
import { formatCount, formatNumber } from '@/lib/format';
import { useUnreadNotifications } from '@/notifications/api';
import { useFeed, useLatestPosts, useSocialSettings } from '@/social/api';
import { PostCard } from '@/social/post-card';
import { IconTile } from '@/ui/app-icon';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ListRow } from '@/ui/list-row';
import { BarButton, Loading, Screen, TopBar } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { SubmitButton } from '@/ui/submit-button';
import { UnreadCount } from '@/ui/unread';
import { feedMark } from '@/unread/news';
import { useSeeing } from '@/unread/seen';

/**
 * Feed: what the people the player follows have done, and what the player did, the newest first.
 * Milestones post themselves; a session is only here when its player shared it. In the header are
 * the ways to the leaderboards, to other players and to what the player was told. What is on screen
 * counts as seen.
 */
export default function FeedScreen() {
  const feed = useFeed();
  const unread = useUnreadNotifications();
  const settings = useSocialSettings();
  const requests = settings.data?.followRequests ?? 0;
  const posts = feed.data?.pages.flatMap((page) => page.posts) ?? [];
  useSeeing('feed', useMe().data?.id, feedMark(posts));
  useNewestOnTop(feed.refetch, feedMark(posts));

  if (!feed.data) {
    return feed.isError ? (
      <ErrorState error={feed.error} onRetry={() => feed.refetch()} />
    ) : (
      <Loading label="Loading the feed" />
    );
  }

  return (
    <Screen
      header={
        <TopBar
          title="Feed"
          actions={
            <>
              <Link href="/leaderboards" asChild>
                <BarButton icon="leaderboard" label="Leaderboards" />
              </Link>
              <Link href="/players" asChild>
                <BarButton icon="follow" label="Find players" />
              </Link>
              <Link href="/notifications" asChild>
                <BarButton
                  icon="notifications"
                  label={
                    unread > 0 ? `Notifications, ${formatNumber(unread)} unread` : 'Notifications'
                  }
                  mark={
                    <UnreadCount
                      count={unread}
                      className="absolute -right-0.5 -top-0.5 border-2 border-background"
                    />
                  }
                />
              </Link>
            </>
          }
        />
      }>

      {requests > 0 && (
        <Card size="flush">
          <ListRow
            href="/follow-requests"
            leading={<IconTile name="follow" tone="primary" />}
            title="Follow requests"
            subtitle={`${formatCount(requests, 'player')} asked to follow you`}
            trailing={<UnreadCount count={requests} />}
          />
        </Card>
      )}

      {posts.length === 0 && (
        <Card size="flush">
          <EmptyState
            icon="feed"
            title="Nothing here yet"
            line="Levels, badges and records of the people you follow show up here, and your own."
          />
          <Divider />
          <ListRow
            href="/players"
            leading={<IconTile name="search" tone="primary" />}
            title="Find players"
            subtitle="Follow somebody to see what they do"
          />
        </Card>
      )}

      {posts.map((post) => (
        <PostCard key={post.id} post={post} />
      ))}

      {feed.hasNextPage && (
        <SubmitButton
          variant="secondary"
          submitting={feed.isFetchingNextPage}
          onPress={() => feed.fetchNextPage()}>
          Show older posts
        </SubmitButton>
      )}
    </Screen>
  );
}

/**
 * A tab stays as it was left, so the dot on it could lead to a feed without the new post. When the
 * player comes to the feed and there is a newer post than the ones on it, it is asked for again.
 */
function useNewestOnTop(refetch: () => unknown, shown: string | undefined): void {
  const focused = useIsFocused();
  const latest = useLatestPosts();
  const newest = feedMark(latest.data?.posts ?? []);
  const behind = focused && newest !== undefined && shown !== undefined && newest > shown;
  useEffect(() => {
    if (behind) {
      refetch();
    }
    // Once per newest post: one that cannot be had any more is not asked for over and over.
  }, [behind, newest, refetch]);
}
