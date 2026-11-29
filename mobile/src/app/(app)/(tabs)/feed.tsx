import { Link } from 'expo-router';
import { View } from 'react-native';

import { formatCount, formatNumber } from '@/lib/format';
import { useUnreadNotifications } from '@/notifications/api';
import { useFeed, useSocialSettings } from '@/social/api';
import { PostCard } from '@/social/post-card';
import { iconFor, IconTile } from '@/ui/app-icon';
import { Button, ButtonIcon } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ListRow } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { SubmitButton } from '@/ui/submit-button';

/**
 * Feed: what the people the player follows have done, and what the player did, the newest first.
 * Milestones post themselves; a session is only here when its player shared it. Above the posts
 * are the ways to other players and to what the player was told.
 */
export default function FeedScreen() {
  const feed = useFeed();
  const unread = useUnreadNotifications();
  const settings = useSocialSettings();
  const requests = settings.data?.followRequests ?? 0;

  if (!feed.data) {
    return feed.isError ? (
      <ErrorState error={feed.error} onRetry={() => feed.refetch()} />
    ) : (
      <Loading label="Loading the feed" />
    );
  }
  const posts = feed.data.pages.flatMap((page) => page.posts);

  return (
    <Screen>
      <ScreenHeader
        title="Feed"
        accessory={
          <Link href="/notifications" asChild>
            <Button
              variant="secondary"
              size="icon"
              aria-label={
                unread > 0 ? `Notifications, ${formatNumber(unread)} unread` : 'Notifications'
              }>
              <ButtonIcon as={iconFor('notifications')} />
              {unread > 0 && (
                <View className="absolute right-3 top-3 h-2.5 w-2.5 rounded-full bg-primary" />
              )}
            </Button>
          </Link>
        }
      />

      <Card size="flush">
        <ListRow
          href="/players"
          leading={<IconTile name="search" tone="primary" />}
          title="Find players"
          subtitle="Follow somebody to see what they do"
        />
        {requests > 0 && (
          <>
            <Divider />
            <ListRow
              href="/follow-requests"
              leading={<IconTile name="follow" tone="primary" />}
              title="Follow requests"
              subtitle={`${formatCount(requests, 'player')} asked to follow you`}
            />
          </>
        )}
      </Card>

      {posts.length === 0 && (
        <Card size="flush">
          <EmptyState
            icon="feed"
            title="Nothing here yet"
            line="Levels, badges and records of the people you follow show up here, and your own."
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
