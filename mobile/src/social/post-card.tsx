import { useMutation } from '@tanstack/react-query';
import { Link } from 'expo-router';
import { Pressable, View } from 'react-native';

import { formatNumber } from '@/lib/format';
import { AppIcon, iconFor, IconTile } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { ErrorNotice } from '@/ui/error-notice';
import { LevelPost, RecordPost, RewardPost, WorkoutPost } from '@/ui/game/post-body';
import { Text } from '@/ui/text';

import { react, type Post, type ReactionKind } from './api';
import {
  commentCount,
  playerName,
  postByline,
  postIcon,
  postLink,
  REACTIONS,
  reactionCount,
  recordLine,
  sharedWorkout,
} from './labels';
import { PlayerAvatar } from './player-avatar';

type PostCardProps = {
  post: Post;
  /** On the post's own screen the comments are underneath, so the card does not lead to them. */
  alone?: boolean;
};

/** As many exercises of a session as the feed lists. The post's own screen has them all. */
const EXERCISES_ON_FEED = 4;

/** What the post is about, in the shape and the colour of its kind. */
function PostBody({ post, alone }: { post: Post; alone: boolean }) {
  const workout = sharedWorkout(post);
  if (workout) {
    return (
      <WorkoutPost
        title={post.headline}
        {...workout}
        limit={alone ? undefined : EXERCISES_ON_FEED}
      />
    );
  }
  switch (post.kind) {
    case 'LEVEL':
      return (
        <LevelPost
          title={post.headline}
          lines={post.lines}
          rank={post.rankId ?? post.author.rankId}
          level={post.level ?? post.author.level}
        />
      );
    case 'REWARD':
      return <RewardPost title={post.headline} lines={post.lines} xp={post.xp} />;
    case 'RECORD':
    case 'LEADERBOARD':
      return (
        <RecordPost
          icon={postIcon(post.kind).name}
          title={post.headline}
          records={post.lines.map(recordLine)}
        />
      );
    default:
      // A session whose sentences are not the usual ones, or a kind this build has never seen.
      return (
        <View className="gap-1">
          <Text variant="heading">{post.headline}</Text>
          {post.lines.map((line) => (
            <Text key={line} className="text-muted-foreground">
              {line}
            </Text>
          ))}
        </View>
      );
  }
}

/**
 * One post of the feed: who, then what they did, and under it the reactions and the way to the
 * comments. The words are the backend's; every kind of post has a look of its own
 * (`ui/game/post-body.tsx`). The author's name opens their page. A reaction is the reader's own
 * one choice: tapping the chosen one takes it back, tapping another changes it.
 */
function PostCard({ post, alone = false }: PostCardProps) {
  const reacting = useMutation({
    mutationFn: (kind: ReactionKind | undefined) => react(post.id, kind),
  });
  const icon = postIcon(post.kind);
  const link = postLink(post);
  // The choice shows at once; the backend's answer confirms it or puts it back.
  const mine = reacting.isPending ? reacting.variables : post.myReaction;

  return (
    <Card>
      <Link href={{ pathname: '/players/[id]', params: { id: post.author.id } }} asChild>
        <Pressable accessibilityRole="link" className="active:opacity-80">
          <View className="flex-row items-center gap-3">
            <PlayerAvatar player={post.author} size={44} rank={post.author.rankId} />
            <View className="min-w-0 flex-1 gap-0.5">
              <Text variant="strong" numberOfLines={1}>
                {post.mine ? `${playerName(post.author)} (you)` : playerName(post.author)}
              </Text>
              <Text variant="muted">{postByline(post)}</Text>
            </View>
            <IconTile name={icon.name} tone={icon.tone} round />
          </View>
        </Pressable>
      </Link>

      <PostBody post={post} alone={alone} />

      {link && (
        <Link href={link.href} asChild>
          <Button variant="link" size="inline" className="self-start">
            <ButtonIcon as={iconFor(post.kind === 'LEADERBOARD' ? 'play' : 'open')} />
            <ButtonText>{link.label}</ButtonText>
          </Button>
        </Link>
      )}

      <ErrorNotice error={reacting.error} />

      <View className="flex-row items-center gap-2">
        {REACTIONS.map((reaction) => {
          const chosen = mine === reaction.kind;
          // What the backend counted, moved by one while the reader's own choice is on its way.
          const counted =
            reactionCount(post, reaction.kind) +
            (chosen ? 1 : 0) -
            (post.myReaction === reaction.kind ? 1 : 0);
          return (
            <Pressable
              key={reaction.kind}
              accessibilityRole="button"
              accessibilityLabel={reaction.label}
              accessibilityState={{ selected: chosen }}
              disabled={reacting.isPending}
              onPress={() => reacting.mutate(chosen ? undefined : reaction.kind)}
              className={`h-9 flex-row items-center gap-1.5 rounded-full px-3 active:opacity-80 ${chosen ? 'bg-primary-soft' : 'bg-secondary'}`}>
              <AppIcon
                name={reaction.icon}
                className={chosen ? 'text-primary' : 'text-muted-foreground'}
              />
              {counted > 0 && (
                <Text
                  variant="muted"
                  className={`font-semibold tabular-nums ${chosen ? 'text-primary' : ''}`}>
                  {formatNumber(counted)}
                </Text>
              )}
            </Pressable>
          );
        })}
        <View className="flex-1" />
        {!alone && (
          <Link href={{ pathname: '/posts/[id]', params: { id: post.id } }} asChild>
            <Button variant="link" size="inline">
              <ButtonIcon as={iconFor('comment')} />
              <ButtonText>{commentCount(post.comments)}</ButtonText>
            </Button>
          </Link>
        )}
      </View>
    </Card>
  );
}

export { PostCard };
