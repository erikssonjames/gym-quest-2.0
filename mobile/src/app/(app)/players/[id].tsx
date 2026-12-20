import { useMutation } from '@tanstack/react-query';
import { Link, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { Pressable, View } from 'react-native';

import { styleFor } from '@/cosmetics/styles';
import { RankSurface } from '@/ui/game/level-card';
import { formatNumber } from '@/lib/format';
import {
  block,
  follow,
  unblock,
  unfollow,
  usePlayerPage,
  usePlayerPosts,
  type PlayerPage,
} from '@/social/api';
import { followAction, hiddenReason, playerName, playerStanding } from '@/social/labels';
import { PlayerAvatar } from '@/social/player-avatar';
import { PostCard } from '@/social/post-card';
import { ReportDialog } from '@/social/report-dialog';
import {
  AlertDialog,
  AlertDialogBackdrop,
  AlertDialogBody,
  AlertDialogContent,
  AlertDialogFooter,
  AlertDialogHeader,
} from '@/ui/alert-dialog';
import { iconFor, IconTile } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { ErrorNotice } from '@/ui/error-notice';
import { NoteList } from '@/ui/note-list';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';

/**
 * One player's page: who they are, how many follow them, the way to follow them, and their posts.
 * A private account shows its posts only to the followers it let in; until then the page says so.
 * At the foot are the ways to report the player and to block them.
 */
export default function PlayerScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const page = usePlayerPage(id);
  const posts = usePlayerPosts(id, page.data?.visible ?? false);

  if (!page.data) {
    return page.isError ? (
      <ErrorState error={page.error} onRetry={() => page.refetch()} />
    ) : (
      <Loading label="Loading the player" />
    );
  }
  const player = page.data;
  const hidden = hiddenReason(player);
  const shown = posts.data?.pages.flatMap((stretch) => stretch.posts) ?? [];

  return (
    <Screen>
      <ScreenHeader
        title={playerName(player)}
        subtitle={playerStanding(player)}
        backTo="/feed"
        accessory={<PlayerAvatar animated player={player} size={72} rank={player.rankId} />}
      />

      {player.visible && <ProfileStyle player={player} />}
      <Card>
        <View className="flex-row gap-3">
          <Count player={player} list="followers" value={player.followers} label="Followers" />
          <Count player={player} list="following" value={player.following} label="Following" />
        </View>
        {player.followsMe && <Text variant="muted">Follows you</Text>}
        {player.me ? (
          <View className="gap-2">
            <Link href="/picture" asChild>
              <Button variant="secondary">
                <ButtonIcon as={iconFor('picture')} />
                <ButtonText>Customize profile</ButtonText>
              </Button>
            </Link>
            <Link href="/social-settings" asChild>
              <Button variant="secondary">
                <ButtonIcon as={iconFor('privacy')} />
                <ButtonText>Privacy and notifications</ButtonText>
              </Button>
            </Link>
          </View>
        ) : (
          <FollowButton player={player} />
        )}
      </Card>

      {hidden ? (
        <Card>
          <NoteList notes={[hidden]} />
        </Card>
      ) : (
        <Section label="Posts">
          <ErrorNotice error={posts.error} />
          {posts.isSuccess && shown.length === 0 && (
            <Card size="flush">
              <EmptyState
                icon="feed"
                title="No posts yet"
                line="Levels, badges and records show up here."
              />
            </Card>
          )}
          {shown.map((post) => (
            <PostCard key={post.id} post={post} />
          ))}
          {posts.hasNextPage && (
            <SubmitButton
              variant="secondary"
              submitting={posts.isFetchingNextPage}
              onPress={() => posts.fetchNextPage()}>
              Show older posts
            </SubmitButton>
          )}
        </Section>
      )}

      {!player.me && <ReportAndBlock player={player} />}
    </Screen>
  );
}

type CountProps = {
  player: PlayerPage;
  list: 'followers' | 'following';
  value: number;
  label: string;
};

/** A count that opens the list it counts, where the reader may see that list. */
function Count({ player, list, value, label }: CountProps) {
  const figure = (
    <View className="flex-1 gap-0.5">
      <Text variant="stat">{formatNumber(value)}</Text>
      <Text variant="label">{label}</Text>
    </View>
  );
  if (!player.visible) {
    return figure;
  }
  return (
    <Link href={{ pathname: '/connections', params: { id: player.id, list } }} asChild>
      <Pressable accessibilityRole="link" className="flex-1 active:opacity-80">
        {figure}
      </Pressable>
    </Link>
  );
}

/**
 * The one main action of a player's page. Following a private account asks first, and the button
 * then says that the request is waiting; pressing it again takes the follow or the request back.
 */
function FollowButton({ player }: { player: PlayerPage }) {
  const change = useMutation({
    mutationFn: async (to: 'follow' | 'unfollow' | 'unblock') => {
      if (to === 'follow') {
        await follow(player.id);
      } else if (to === 'unfollow') {
        await unfollow(player.id);
      } else {
        await unblock(player.id);
      }
    },
  });
  const action = followAction(player.relation);

  return (
    <View className="gap-3">
      <ErrorNotice error={change.error} />
      {player.blocked ? (
        <SubmitButton
          variant="secondary"
          submitting={change.isPending}
          onPress={() => change.mutate('unblock')}>
          Unblock
        </SubmitButton>
      ) : (
        <SubmitButton
          variant={action.following ? 'secondary' : 'default'}
          submitting={change.isPending}
          onPress={() => change.mutate(action.following ? 'unfollow' : 'follow')}>
          {action.label}
        </SubmitButton>
      )}
    </View>
  );
}

/** At the foot of somebody else's page: telling a reviewer about them, and blocking them. */
function ReportAndBlock({ player }: { player: PlayerPage }) {
  const [reporting, setReporting] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const blocking = useMutation({ mutationFn: () => block(player.id) });

  return (
    <View className="gap-1">
      <Button variant="ghost" onPress={() => setReporting(true)}>
        <ButtonIcon as={iconFor('report')} />
        <ButtonText>Report player</ButtonText>
      </Button>
      {!player.blocked && (
        <Button variant="ghost" onPress={() => setConfirming(true)}>
          <ButtonIcon as={iconFor('ban')} className="text-destructive" />
          <ButtonText className="text-destructive">Block player</ButtonText>
        </Button>
      )}

      <ReportDialog
        subject={reporting ? { kind: 'PLAYER', id: player.id } : null}
        onClose={() => setReporting(false)}
      />

      <AlertDialog isOpen={confirming} onClose={() => setConfirming(false)} size="md">
        <AlertDialogBackdrop />
        <AlertDialogContent>
          <AlertDialogHeader>
            <View className="flex-row items-center gap-3">
              <IconTile name="ban" />
              <Text variant="heading">Block {playerName(player)}?</Text>
            </View>
          </AlertDialogHeader>
          <AlertDialogBody>
            <View className="gap-3">
              <Text className="text-muted-foreground">
                Neither of you sees the other from then on: not the page, not the posts, not the
                comments. If you follow each other, that ends. They are not told.
              </Text>
              <ErrorNotice error={blocking.error} />
            </View>
          </AlertDialogBody>
          <AlertDialogFooter>
            <Button variant="secondary" className="flex-1" onPress={() => setConfirming(false)}>
              <ButtonText>Cancel</ButtonText>
            </Button>
            <SubmitButton
              variant="destructive"
              className="flex-1"
              submitting={blocking.isPending}
              onPress={() => blocking.mutate(undefined, { onSuccess: () => setConfirming(false) })}>
              Block
            </SubmitButton>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </View>
  );
}

function ProfileStyle({ player }: { player: PlayerPage }) {
  const { look } = styleFor(player.face?.cardStyle);
  if (!look) return null;
  return (
    <Card className="overflow-hidden border-0">
      <RankSurface look={look} />
      <Text variant="label" style={{ color: look.quiet }}>{player.rankName}</Text>
      <Text variant="title" style={{ color: look.text }}>Level {formatNumber(player.level)}</Text>
    </Card>
  );
}
