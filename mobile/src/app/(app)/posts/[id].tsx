import { useForm } from '@tanstack/react-form';
import { useMutation } from '@tanstack/react-query';
import { Link, router, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { Pressable, View } from 'react-native';

import { formatDay } from '@/lib/format';
import { newId } from '@/lib/ids';
import {
  commentsInOrder,
  removeComment,
  removePost,
  useComments,
  usePost,
  writeComment,
  type Comment,
  type Post,
} from '@/social/api';
import { playerName } from '@/social/labels';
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
import { iconFor } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ErrorNotice } from '@/ui/error-notice';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { SubmitButton } from '@/ui/submit-button';
import { Text } from '@/ui/text';
import { TextField } from '@/ui/text-field';

/** What a report can be about on this screen: the post, or one of the comments under it. */
type Reported = { kind: 'POST' | 'COMMENT'; id: string } | null;

/**
 * One post with the comments under it, the oldest first, and the field to write one. The latest
 * comments are there at once, next to the field; the ones before them are asked for a stretch at
 * a time from the top of the list. A comment is not edited: whoever wrote it can remove it, and so
 * can the owner of the post. Anybody else can report it, and the post too.
 */
export default function PostScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const post = usePost(id);
  const comments = useComments(id);
  const written = comments.data ? commentsInOrder(comments.data.pages) : undefined;
  const [reported, setReported] = useState<Reported>(null);

  if (!post.data) {
    return post.isError ? (
      <ErrorState error={post.error} onRetry={() => post.refetch()} />
    ) : (
      <Loading label="Loading the post" />
    );
  }

  return (
    <Screen>
      <ScreenHeader title="Post" backTo="/feed" />

      <PostCard post={post.data} alone />

      <Section label="Comments">
        <ErrorNotice error={comments.error} />
        {comments.hasNextPage && (
          <SubmitButton
            variant="secondary"
            submitting={comments.isFetchingNextPage}
            onPress={() => comments.fetchNextPage()}>
            Show earlier comments
          </SubmitButton>
        )}
        <Card size="flush">
          {written?.length === 0 && (
            <EmptyState icon="comment" title="No comments yet" line="Be the first to say something." />
          )}
          {written?.map((comment, index) => (
            <View key={comment.id}>
              {index > 0 && <Divider />}
              <CommentRow
                postId={id}
                comment={comment}
                onReport={() => setReported({ kind: 'COMMENT', id: comment.id })}
              />
            </View>
          ))}
        </Card>
        <WriteComment postId={id} />
      </Section>

      <PostActions post={post.data} onReport={() => setReported({ kind: 'POST', id })} />

      <ReportDialog subject={reported} onClose={() => setReported(null)} />
    </Screen>
  );
}

type CommentRowProps = {
  postId: string;
  comment: Comment;
  onReport: () => void;
};

/** One comment: who wrote it and when, what it says, and the one thing the reader can do about it. */
function CommentRow({ postId, comment, onReport }: CommentRowProps) {
  const remove = useMutation({ mutationFn: () => removeComment(postId, comment.id) });
  return (
    <View className="gap-1 px-4 py-3">
      <View className="flex-row items-center gap-2">
        <Link href={{ pathname: '/players/[id]', params: { id: comment.author.id } }} asChild>
          <Pressable accessibilityRole="link" className="min-w-0 flex-1 active:opacity-80">
            <View className="flex-row items-center gap-2">
              <PlayerAvatar player={comment.author} size={28} />
              <Text variant="strong" className="min-w-0 flex-1" numberOfLines={1}>
                {playerName(comment.author)}
              </Text>
            </View>
          </Pressable>
        </Link>
        <Text variant="muted">{formatDay(comment.createdAt)}</Text>
      </View>
      <Text>{comment.text}</Text>
      <ErrorNotice error={remove.error} />
      {comment.removable ? (
        <Button
          variant="link"
          size="inline"
          className="self-start"
          isDisabled={remove.isPending}
          onPress={() => remove.mutate()}>
          <ButtonText className="text-muted-foreground">Remove</ButtonText>
        </Button>
      ) : (
        <Button variant="link" size="inline" className="self-start" onPress={onReport}>
          <ButtonText className="text-muted-foreground">Report</ButtonText>
        </Button>
      )}
    </View>
  );
}

/** The field under the comments. The phone names each comment, so a press that is repeated writes it once. */
function WriteComment({ postId }: { postId: string }) {
  const send = useMutation({
    mutationFn: (comment: { id: string; text: string }) => writeComment(postId, comment.id, comment.text),
  });
  const form = useForm({
    defaultValues: { text: '' },
    onSubmit: ({ value, formApi }) =>
      send.mutate({ id: newId(), text: value.text.trim() }, { onSuccess: () => formApi.reset() }),
  });

  return (
    <Card>
      <form.Field
        name="text"
        validators={{
          onSubmit: ({ value }) => (value.trim().length === 0 ? 'Write a few words.' : undefined),
        }}>
        {(field) => (
          <TextField field={field} label="Your comment" maxLength={500} multiline />
        )}
      </form.Field>
      <ErrorNotice error={send.error} />
      <SubmitButton submitting={send.isPending} onPress={() => form.handleSubmit()}>
        Comment
      </SubmitButton>
    </Card>
  );
}

/**
 * At the foot of a post: its owner takes it off the feed, anybody else reports it. A post that
 * posted itself can be taken off like one that was shared.
 */
function PostActions({ post, onReport }: { post: Post; onReport: () => void }) {
  const [confirming, setConfirming] = useState(false);
  const remove = useMutation({ mutationFn: () => removePost(post.id) });

  if (!post.mine) {
    return (
      <Button variant="ghost" onPress={onReport}>
        <ButtonIcon as={iconFor('report')} />
        <ButtonText>Report post</ButtonText>
      </Button>
    );
  }
  return (
    <>
      <Button variant="ghost" onPress={() => setConfirming(true)}>
        <ButtonIcon as={iconFor('delete')} className="text-destructive" />
        <ButtonText className="text-destructive">Take off the feed</ButtonText>
      </Button>

      <AlertDialog isOpen={confirming} onClose={() => setConfirming(false)} size="md">
        <AlertDialogBackdrop />
        <AlertDialogContent>
          <AlertDialogHeader>
            <Text variant="heading">Take this post off the feed?</Text>
          </AlertDialogHeader>
          <AlertDialogBody>
            <View className="gap-3">
              <Text className="text-muted-foreground">
                {post.kind === 'WORKOUT'
                  ? 'Nobody sees it any more. The session itself stays, and can be shared again.'
                  : 'Nobody sees it any more.'}
              </Text>
              <ErrorNotice error={remove.error} />
            </View>
          </AlertDialogBody>
          <AlertDialogFooter>
            <Button variant="secondary" className="flex-1" onPress={() => setConfirming(false)}>
              <ButtonText>Keep it</ButtonText>
            </Button>
            <SubmitButton
              variant="destructive"
              className="flex-1"
              submitting={remove.isPending}
              onPress={() =>
                remove.mutate(undefined, {
                  onSuccess: () => (router.canGoBack() ? router.back() : router.replace('/feed')),
                })
              }>
              Take off
            </SubmitButton>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </>
  );
}
