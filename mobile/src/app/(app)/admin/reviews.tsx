import { Link } from 'expo-router';
import { useState } from 'react';
import { Pressable, View } from 'react-native';

import { formatDay, joinMeta } from '@/lib/format';
import { VideoPanel } from '@/media/video-panel';
import { useDecideReview, useReviews, type Review } from '@/moderation/api';
import { reviewActions } from '@/moderation/labels';
import { ReasonDialog } from '@/moderation/reason-dialog';
import { IconTile } from '@/ui/app-icon';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { ErrorNotice } from '@/ui/error-notice';
import { ListRow } from '@/ui/list-row';
import { NoteList } from '@/ui/note-list';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';

/**
 * For admins: everything that waits for a person to decide, the one that has waited longest
 * first. Held XP, appeals, videos for quests and leaderboards, and what players reported are in one queue, each described
 * in the backend's own sentences, with its video when it has one. A decision is final. The backend
 * refuses everyone who is not an admin, whatever this screen shows.
 */
export default function ReviewsScreen() {
  const reviews = useReviews();
  const decide = useDecideReview();
  const [deciding, setDeciding] = useState<{ review: Review; approved: boolean } | null>(null);

  if (!reviews.data) {
    return reviews.isError ? (
      <ErrorState error={reviews.error} onRetry={() => reviews.refetch()} />
    ) : (
      <Loading label="Loading the review queue" />
    );
  }

  const sending = decide.isPending ? decide.variables : undefined;
  const asked = deciding ? reviewActions(deciding.review.kind) : undefined;

  return (
    <Screen>
      <ScreenHeader
        title="Review queue"
        subtitle="What waits for a person to decide. The oldest comes first."
        backTo="/settings"
      />

      <ErrorNotice error={decide.error} />

      {reviews.data.length === 0 && (
        <Card size="flush">
          <EmptyState
            icon="review"
            title="Nothing to review"
            line="Held XP, appeals, videos and reports show up here."
          />
        </Card>
      )}

      {reviews.data.map((review) => {
        const actions = reviewActions(review.kind);
        const appeal = review.kind === 'APPEAL';
        return (
          <Card key={review.id}>
            <Link href={{ pathname: '/admin/player/[id]', params: { id: review.userId } }} asChild>
              <Pressable accessibilityRole="link" className="active:opacity-80">
                <View className="flex-row items-center gap-3">
                  <IconTile name={actions.icon} />
                  <View className="min-w-0 flex-1 gap-0.5">
                    <Text variant="strong" numberOfLines={1}>
                      {review.username ? `@${review.username}` : 'A player without a username'}
                    </Text>
                    <Text variant="muted">
                      {joinMeta(actions.name, formatDay(review.occurredAt ?? review.openedAt))}
                    </Text>
                  </View>
                </View>
              </Pressable>
            </Link>

            <Text>{review.summary}</Text>
            {review.notes.length > 0 && <NoteList notes={review.notes} />}
            {review.videoId && <VideoPanel videoId={review.videoId} />}

            <View className="flex-row gap-3">
              <Button
                variant="secondary"
                className="flex-1"
                isDisabled={decide.isPending}
                onPress={() => setDeciding({ review, approved: false })}>
                <ButtonText>{actions.refuse}</ButtonText>
              </Button>
              <SubmitButton
                className="flex-1"
                submitting={sending?.reviewId === review.id && sending.approved}
                isDisabled={decide.isPending}
                onPress={() =>
                  // An appeal is answered in words. Held XP is paid, and a video accepted, without ceremony.
                  appeal
                    ? setDeciding({ review, approved: true })
                    : decide.mutate({ reviewId: review.id, approved: true })
                }>
                {actions.approve}
              </SubmitButton>
            </View>
          </Card>
        );
      })}

      <Section label="Looking back">
        <Card size="flush">
          <ListRow
            href="/admin/decided"
            leading={<IconTile name="history" />}
            title="Decided reviews"
            subtitle="What was decided, by whom, and what they wrote"
          />
        </Card>
      </Section>

      <Section label="Players">
        <Card size="flush">
          <ListRow
            href="/admin/players"
            leading={<IconTile name="players" tone="primary" />}
            title="Find a player"
            subtitle="Their sessions, trust and sanctions"
          />
        </Card>
      </Section>

      <ReasonDialog
        isOpen={deciding !== null}
        title={
          deciding?.approved ? 'Grant this appeal?' : (asked?.refuseTitle ?? '')
        }
        body={
          deciding?.approved
            ? 'The sanction is lifted, and what it took is given back.'
            : `${asked?.refusing ?? ''} This cannot be undone.`
        }
        fieldLabel={asked?.noteLabel ?? ''}
        hint={asked?.playerReadsNote ? 'The player reads this.' : undefined}
        confirmLabel={deciding?.approved ? (asked?.approve ?? '') : (asked?.refuse ?? '')}
        destructive={deciding !== null && !deciding.approved}
        onClose={() => setDeciding(null)}
        onConfirm={(note) => {
          if (deciding) {
            decide.mutate({ reviewId: deciding.review.id, approved: deciding.approved, note });
          }
          setDeciding(null);
        }}
      />
    </Screen>
  );
}
