import { Link } from 'expo-router';
import { Pressable, View } from 'react-native';

import { formatDay, joinMeta } from '@/lib/format';
import { useDecidedReviews } from '@/moderation/api';
import { decisionLabel, reviewActions } from '@/moderation/labels';
import { IconTile } from '@/ui/app-icon';
import { Card } from '@/ui/card';
import { NoteList } from '@/ui/note-list';
import { Loading, Screen, ScreenHeader } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';

/**
 * For admins: what was decided in the review queue, the latest decision first. Each entry is the
 * review as it stood, in the backend's own sentences, with how it went, who decided and what they
 * wrote down. Nothing can be changed here: a decision is final. A review about an account that
 * was erased since is gone with the account.
 */
export default function DecidedReviewsScreen() {
  const decided = useDecidedReviews();

  if (!decided.data) {
    return decided.isError ? (
      <ErrorState error={decided.error} onRetry={() => decided.refetch()} />
    ) : (
      <Loading label="Loading the decisions" />
    );
  }
  const reviews = decided.data.pages.flatMap((page) => page.reviews);

  return (
    <Screen>
      <ScreenHeader
        title="Decided reviews"
        subtitle="What was decided. The latest comes first."
        backTo="/admin/reviews"
      />

      {reviews.length === 0 && (
        <Card size="flush">
          <EmptyState
            icon="history"
            title="Nothing decided yet"
            line="A review shows up here once somebody has decided it."
          />
        </Card>
      )}

      {reviews.map((review) => {
        const words = reviewActions(review.kind);
        return (
          <Card key={review.id}>
            <Link href={{ pathname: '/admin/player/[id]', params: { id: review.userId } }} asChild>
              <Pressable accessibilityRole="link" className="active:opacity-80">
                <View className="flex-row items-center gap-3">
                  <IconTile name={words.icon} />
                  <View className="min-w-0 flex-1 gap-0.5">
                    <Text variant="strong" numberOfLines={1}>
                      {review.username ? `@${review.username}` : 'A player without a username'}
                    </Text>
                    <Text variant="muted">{joinMeta(words.name, formatDay(review.openedAt))}</Text>
                  </View>
                </View>
              </Pressable>
            </Link>

            <Text>{review.summary}</Text>
            {review.notes.length > 0 && <NoteList notes={review.notes} />}

            <View className="gap-0.5">
              <Text variant="strong">{decisionLabel(review.kind, review.approved)}</Text>
              <Text variant="muted">
                {joinMeta(
                  review.decidedBy ? `By @${review.decidedBy}` : 'By a reviewer without a username',
                  formatDay(review.decidedAt)
                )}
              </Text>
              {review.note && <Text>{`“${review.note}”`}</Text>}
            </View>
          </Card>
        );
      })}

      {decided.hasNextPage && (
        <SubmitButton
          variant="secondary"
          submitting={decided.isFetchingNextPage}
          onPress={() => decided.fetchNextPage()}>
          Show older ones
        </SubmitButton>
      )}
    </Screen>
  );
}
