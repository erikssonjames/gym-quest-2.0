import { useMutation } from '@tanstack/react-query';
import { Link, type Href } from 'expo-router';
import { Fragment, useState } from 'react';
import { Pressable, View } from 'react-native';

import { formatNumber, joinMeta } from '@/lib/format';
import { skillOf } from '@/progression/labels';
import { badgeView } from '@/quests/labels';
import { recordView } from '@/records/labels';
import {
  block,
  follow,
  unblock,
  unfollow,
  usePlayerPage,
  usePlayerPosts,
  usePlayerProgress,
  type PlayerPage,
  type ProfileProgress,
} from '@/social/api';
import { followAction, hiddenReason, playerName } from '@/social/labels';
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
import { Divider } from '@/ui/divider';
import { ErrorNotice } from '@/ui/error-notice';
import { LevelCard } from '@/ui/game/level-card';
import { RankEmblem } from '@/ui/game/rank-emblem';
import { BadgeRow, RecordRow, SkillRow } from '@/ui/game/rows';
import { ListRow, Stat } from '@/ui/list-row';
import { NoteList } from '@/ui/note-list';
import { Loading, Screen, Section, TopBar } from '@/ui/screen';
import { Segmented } from '@/ui/segmented';
import { EmptyState, ErrorState } from '@/ui/states';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';

type Part = 'progress' | 'posts';

const PARTS: { value: Part; label: string }[] = [
  { value: 'progress', label: 'Progress' },
  { value: 'posts', label: 'Posts' },
];

type PlayerProfileProps = {
  id: string;
  /** Shows a back arrow in the top bar, as on a screen that was opened from somewhere. */
  backTo?: Href;
  /** `BarButton`s at the right end of the top bar: the gear on the player's own. */
  actions?: React.ReactNode;
  /** Something only the player sees of their own profile, above everything else. */
  top?: React.ReactNode;
  /** What only the player sees of their own progress, at the top of the `Progress` part. */
  ownProgress?: React.ReactNode;
};

/**
 * A player's profile, the same for the player themself as for anybody else. Laid out like the
 * profiles people know from elsewhere, so that the switch between progress and posts is high on the
 * screen: their name in the top bar; their picture with who follows them beside it; their rank and
 * the one button; and then either their progress (level card, rank, skills, badges, latest records)
 * or their posts. The progress is everybody's to see; a private account shows its posts only to the
 * followers it let in. Somebody else's profile ends with the ways to report and to block them.
 */
export function PlayerProfile({ id, backTo, actions, top, ownProgress }: PlayerProfileProps) {
  const page = usePlayerPage(id);
  const [view, setView] = useState<Part>('progress');
  const progress = usePlayerProgress(id, page.data !== undefined && !page.data.blocked);

  if (!page.data) {
    return page.isError ? (
      <ErrorState error={page.error} onRetry={() => page.refetch()} />
    ) : (
      <Loading label="Loading the player" />
    );
  }
  const player = page.data;

  return (
    <Screen header={<TopBar title={playerName(player)} backTo={backTo} actions={actions} />}>
      {top}

      {player.blocked ? (
        <Card>
          <View className="flex-row items-center gap-3">
            <PlayerAvatar player={player} size={56} rank={player.rankId} />
            <Text variant="heading" className="min-w-0 flex-1" numberOfLines={1}>
              {playerName(player)}
            </Text>
          </View>
          <NoteList notes={[hiddenReason(player) ?? '']} />
          <FollowButton player={player} />
        </Card>
      ) : (
        <>
          <View className="gap-4">
            <Identity player={player} progress={progress.data} />
            {player.me ? (
              <Link href="/picture" asChild>
                <Button variant="secondary" size="sm">
                  <ButtonIcon as={iconFor('picture')} />
                  <ButtonText>Customize profile</ButtonText>
                </Button>
              </Link>
            ) : (
              <FollowButton player={player} />
            )}
          </View>

          <Segmented label="Show" options={PARTS} value={view} onChange={setView} />

          {view === 'progress' ? (
            progress.data ? (
              <>
                <LevelCard
                  cardStyle={player.face?.cardStyle}
                  level={progress.data.level}
                  rank={progress.data.rank}
                  nextRank={progress.data.nextRank}
                  totalXp={progress.data.totalXp}
                  xpIntoLevel={progress.data.xpIntoLevel}
                  xpForLevel={progress.data.xpForLevel}
                />
                {player.me && ownProgress}
                <ProgressPart progress={progress.data} mine={player.me} />
              </>
            ) : progress.isError ? (
              <ErrorNotice error={progress.error} />
            ) : (
              <Loading label="Loading the progress" />
            )
          ) : (
            <PostsPart player={player} />
          )}
        </>
      )}

      {!player.me && <ReportAndBlock player={player} />}
    </Screen>
  );
}

/**
 * The top of a profile, on the screen's own background: the picture, with the followers, whom they
 * follow and the week streak beside it, and under it the rank and level and what else there is to
 * know about the account. The streak is left out until the progress has answered; the rank and level
 * the page knows are shown at once.
 */
function Identity({ player, progress }: { player: PlayerPage; progress?: ProfileProgress }) {
  const rankId = progress?.rank.id ?? player.rankId;
  const about = joinMeta(
    player.privateAccount && 'Private account',
    !player.me && player.followsMe && 'Follows you'
  );

  return (
    <View className="gap-3">
      <View className="flex-row items-center gap-4">
        <PlayerAvatar animated player={player} size={84} rank={rankId} />
        <View className="min-w-0 flex-1 flex-row">
          <Count player={player} list="followers" value={player.followers} label="Followers" />
          <Count player={player} list="following" value={player.following} label="Following" />
          {progress && <Figure value={formatNumber(progress.streakWeeks)} label="Week streak" />}
        </View>
      </View>
      <View className="gap-0.5">
        <Text variant="strong" numberOfLines={1}>
          {progress?.rank.name ?? player.rankName} · Level{' '}
          {formatNumber(progress?.level ?? player.level)}
        </Text>
        {about !== '' && (
          <Text variant="muted" numberOfLines={1}>
            {about}
          </Text>
        )}
      </View>
    </View>
  );
}

/** A number over what it counts, in the row beside the picture. */
function Figure({ value, label }: { value: string; label: string }) {
  return (
    <View className="flex-1 items-center gap-0.5">
      <Text variant="heading" className="tabular-nums">
        {value}
      </Text>
      <Text variant="muted" numberOfLines={1}>
        {label}
      </Text>
    </View>
  );
}

/**
 * What the player has reached: the rank, the levels of the skills, every badge with the ones they
 * hold first, and the exercises with their latest records. The player's own rank opens the ranks.
 */
function ProgressPart({ progress, mine }: { progress: ProfileProgress; mine: boolean }) {
  const { rank, nextRank } = progress;
  const held = progress.badges.filter((badge) => badge.tier > 0).length;
  const badges = [...progress.badges].sort((a, b) => Number(b.tier > 0) - Number(a.tier > 0));

  return (
    <>
      <Card size="flush">
        <ListRow
          href={mine ? '/ranks' : undefined}
          leading={<RankEmblem rank={rank.id} size={48} />}
          title={rank.name}
          subtitle={
            nextRank
              ? `${nextRank.name} at level ${formatNumber(nextRank.level)}`
              : 'The highest rank there is'
          }
        />
      </Card>

      <Card>
        <View className="flex-row gap-3">
          <Stat value={formatNumber(progress.totalLevel)} label="Total level" />
          <Stat value={`${formatNumber(held)} / ${formatNumber(progress.badges.length)}`} label="Badges" />
        </View>
      </Card>

      <Section label="Skills" icon="countSkills" tone="xp">
        <Card size="flush">
          {progress.skills.map((skill, index) => {
            const { label, icon } = skillOf(skill.skill);
            return (
              <Fragment key={skill.skill}>
                {index > 0 && <Divider />}
                <SkillRow
                  icon={icon}
                  name={label}
                  level={skill.level}
                  xpIntoLevel={skill.xpIntoLevel}
                  xpForLevel={skill.xpForLevel}
                />
              </Fragment>
            );
          })}
        </Card>
      </Section>

      <Section label="Latest records" icon="personalRecord" tone="record">
        <Card size="flush">
          {progress.records.length === 0 && (
            <EmptyState
              icon="personalRecord"
              title="No records yet"
              line="The best set of every exercise shows up here."
            />
          )}
          {progress.records.map((exercise, index) => {
            // The first measure of an exercise is the one it is best known by: its heaviest set.
            const best = exercise.records[0];
            if (!best) {
              return null;
            }
            const row = recordView(best, exercise.kind);
            return (
              <Fragment key={exercise.exerciseId}>
                {index > 0 && <Divider />}
                <RecordRow
                  icon={row.icon}
                  title={exercise.exerciseName}
                  detail={joinMeta(row.title, row.detail)}
                  amount={row.amount}
                />
              </Fragment>
            );
          })}
        </Card>
      </Section>

      <Section label="Badges" icon="rank" tone="xp">
        <Card size="flush">
          {badges.map((badge, index) => (
            <Fragment key={badge.id}>
              {index > 0 && <Divider />}
              <BadgeRow {...badgeView(badge)} />
            </Fragment>
          ))}
        </Card>
      </Section>
    </>
  );
}

/** The player's posts, newest first, a stretch at a time; or why the reader may not read them. */
function PostsPart({ player }: { player: PlayerPage }) {
  const posts = usePlayerPosts(player.id, player.visible);
  const hidden = hiddenReason(player);
  const shown = posts.data?.pages.flatMap((stretch) => stretch.posts) ?? [];

  if (hidden) {
    return (
      <Card>
        <NoteList notes={[hidden]} />
      </Card>
    );
  }
  return (
    <View className="gap-3">
      <ErrorNotice error={posts.error} />
      {posts.isPending && <Loading label="Loading the posts" />}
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
    </View>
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
  const figure = <Figure value={formatNumber(value)} label={label} />;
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
 * The one main action of somebody else's profile. Following a private account asks first, and the
 * button then says that the request is waiting; pressing it again takes the follow or the request
 * back.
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
          size="sm"
          submitting={change.isPending}
          onPress={() => change.mutate('unblock')}>
          Unblock
        </SubmitButton>
      ) : (
        <SubmitButton
          variant={action.following ? 'secondary' : 'default'}
          size="sm"
          submitting={change.isPending}
          onPress={() => change.mutate(action.following ? 'unfollow' : 'follow')}>
          {action.label}
        </SubmitButton>
      )}
    </View>
  );
}

/** At the foot of somebody else's profile: telling a reviewer about them, and blocking them. */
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
                Neither of you sees the other from then on: not the profile, not the posts, not the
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
