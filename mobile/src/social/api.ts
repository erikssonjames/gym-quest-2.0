import { useInfiniteQuery, useQuery, type InfiniteData } from '@tanstack/react-query';

import { api } from '@/api/client';
import { unwrap } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import type { components } from '@/api/schema';

import { FEED, PROFILES, SOCIAL } from './keys';

/**
 * What the app asks the backend about other players: the feed, the people a player follows and is
 * followed by, and what they say to each other's posts. The backend decides who sees what, and
 * writes every post in its own sentences; the app shows what it is sent. Nothing of this is kept
 * on the phone: a feed that is a day old is not worth opening without a connection.
 */

export type Post = components['schemas']['Post'];
export type SharedWorkout = components['schemas']['SharedWorkout'];
export type FeedPage = components['schemas']['FeedPage'];
export type PostKind = Post['kind'];
export type ReactionKind = NonNullable<Post['myReaction']>;
export type Comment = components['schemas']['Comment'];
export type CommentPage = components['schemas']['CommentPage'];
export type PlayerCard = components['schemas']['PlayerCard'];
export type PlayerPage = components['schemas']['PlayerPage'];
export type ProfileProgress = components['schemas']['ProfileProgress'];
export type Relation = PlayerCard['relation'];
export type FollowRequest = components['schemas']['FollowRequest'];
export type SocialSettings = components['schemas']['SocialSettings'];
export type ReportRequest = components['schemas']['ReportRequest'];
export type ReportReason = ReportRequest['reason'];

const HOME = [...FEED, 'home'] as const;
const LATEST = [...FEED, 'latest'] as const;
const PLAYERS = [...SOCIAL, 'players'] as const;
const SETTINGS = [...SOCIAL, 'settings'] as const;
const REQUESTS = [...SOCIAL, 'requests'] as const;
const BLOCKS = [...SOCIAL, 'blocks'] as const;
const postsOf = (userId: string) => [...FEED, 'player', userId] as const;
const postKey = (postId: string) => [...FEED, 'post', postId] as const;
const commentsKey = (postId: string) => [...FEED, 'comments', postId] as const;
const shareKey = (workoutId: string) => [...FEED, 'share', workoutId] as const;
const pageKey = (userId: string) => [...PLAYERS, 'page', userId] as const;

/** The player's feed: the posts of everybody they follow and their own, newest first, a stretch at a time. */
export function useFeed() {
  return useInfiniteQuery({
    queryKey: HOME,
    queryFn: async ({ pageParam }) =>
      unwrap(
        await api.GET('/api/v1/feed', { params: { query: pageParam ? { before: pageParam } : {} } })
      ),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (page) => page.next,
  });
}

/** How often the app looks for new posts while it is open. */
const LATEST_EVERY_MS = 2 * 60_000;

/** The top of the feed, asked for now and then, to tell the player that there is something new on it. */
export function useLatestPosts() {
  return useQuery({
    queryKey: LATEST,
    queryFn: async () => unwrap(await api.GET('/api/v1/feed', { params: { query: {} } })),
    refetchInterval: LATEST_EVERY_MS,
  });
}

/** One player's posts, newest first. Only asked for when the reader may read them. */
export function usePlayerPosts(userId: string, enabled: boolean) {
  return useInfiniteQuery({
    queryKey: postsOf(userId),
    queryFn: async ({ pageParam }) =>
      unwrap(
        await api.GET('/api/v1/players/{userId}/posts', {
          params: { path: { userId }, query: pageParam ? { before: pageParam } : {} },
        })
      ),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (page) => page.next,
    enabled,
  });
}

export function usePost(postId: string) {
  return useQuery({
    queryKey: postKey(postId),
    queryFn: async () =>
      unwrap(await api.GET('/api/v1/feed/posts/{postId}', { params: { path: { postId } } })),
  });
}

/**
 * The comments under a post, a stretch at a time: the latest first, then the ones before them.
 * Within a stretch the oldest comes first; `commentsInOrder` puts the stretches together.
 */
export function useComments(postId: string) {
  return useInfiniteQuery({
    queryKey: commentsKey(postId),
    queryFn: async ({ pageParam }) =>
      unwrap(
        await api.GET('/api/v1/feed/posts/{postId}/comments', {
          params: { path: { postId }, query: pageParam ? { before: pageParam } : {} },
        })
      ),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (page) => page.earlier,
  });
}

/** Every comment that was asked for so far, the oldest first, as a conversation is read. */
export function commentsInOrder(pages: CommentPage[]): Comment[] {
  return [...pages].reverse().flatMap((page) => page.comments);
}

/** Puts a post the backend just answered with in the place of every copy of it the app holds. */
function takeIn(post: Post) {
  queryClient.setQueryData(postKey(post.id), post);
  queryClient.setQueriesData<InfiniteData<FeedPage>>({ queryKey: FEED }, (feed) =>
    feed && 'pages' in feed
      ? {
          ...feed,
          pages: feed.pages.map((page) => ({
            ...page,
            posts: page.posts.map((known) => (known.id === post.id ? post : known)),
          })),
        }
      : feed
  );
}

/** Reacts to a post, changes the reaction, or with `undefined` takes it back. */
export async function react(postId: string, kind: ReactionKind | undefined): Promise<void> {
  const params = { path: { postId } };
  takeIn(
    kind
      ? unwrap(await api.PUT('/api/v1/feed/posts/{postId}/reaction', { params, body: { kind } }))
      : unwrap(await api.DELETE('/api/v1/feed/posts/{postId}/reaction', { params }))
  );
}

/** Writes a comment under an id the phone chose (UUIDv7), so sending it again writes it once. */
export async function writeComment(postId: string, commentId: string, text: string): Promise<void> {
  const written = unwrap(
    await api.PUT('/api/v1/feed/posts/{postId}/comments/{commentId}', {
      params: { path: { postId, commentId } },
      body: { text },
    })
  );
  // The newest comment belongs at the end of the latest stretch, which is the first one asked for.
  queryClient.setQueryData<InfiniteData<CommentPage>>(commentsKey(postId), (thread) =>
    thread && !thread.pages.some((page) => page.comments.some((known) => known.id === written.id))
      ? {
          ...thread,
          pages: thread.pages.map((page, index) =>
            index === 0 ? { ...page, comments: [...page.comments, written] } : page
          ),
        }
      : thread
  );
  await queryClient.invalidateQueries({ queryKey: postKey(postId) });
}

export async function removeComment(postId: string, commentId: string): Promise<void> {
  unwrap(
    await api.DELETE('/api/v1/feed/posts/{postId}/comments/{commentId}', {
      params: { path: { postId, commentId } },
    })
  );
  queryClient.setQueryData<InfiniteData<CommentPage>>(commentsKey(postId), (thread) =>
    thread && {
      ...thread,
      pages: thread.pages.map((page) => ({
        ...page,
        comments: page.comments.filter((known) => known.id !== commentId),
      })),
    }
  );
  await queryClient.invalidateQueries({ queryKey: postKey(postId) });
}

/** Takes one of the player's own posts off the feed. */
export async function removePost(postId: string): Promise<void> {
  unwrap(await api.DELETE('/api/v1/feed/posts/{postId}', { params: { path: { postId } } }));
  await queryClient.invalidateQueries({ queryKey: FEED });
}

/** Whether a finished session of the player's is on the feed. A session is never posted by itself. */
export function useWorkoutShare(workoutId: string, enabled: boolean) {
  return useQuery({
    queryKey: shareKey(workoutId),
    queryFn: async () =>
      unwrap(await api.GET('/api/v1/feed/workouts/{workoutId}', { params: { path: { workoutId } } })),
    enabled,
  });
}

export async function shareWorkout(workoutId: string): Promise<void> {
  const shared = unwrap(
    await api.PUT('/api/v1/feed/workouts/{workoutId}', { params: { path: { workoutId } } })
  );
  queryClient.setQueryData(shareKey(workoutId), shared);
  await queryClient.invalidateQueries({ queryKey: HOME });
}

/** The players whose username starts like this. */
export function useFindPlayers(username: string) {
  return useQuery({
    queryKey: [...PLAYERS, 'find', username],
    queryFn: async () =>
      unwrap(await api.GET('/api/v1/players', { params: { query: { username } } })),
    enabled: username.length > 0,
    placeholderData: (previous: PlayerCard[] | undefined) => previous,
  });
}

/** One player's page: who they are, and how the reader stands to them. */
export function usePlayerPage(userId: string, enabled: boolean = true) {
  return useQuery({
    queryKey: pageKey(userId),
    queryFn: async () =>
      unwrap(await api.GET('/api/v1/players/{userId}', { params: { path: { userId } } })),
    enabled,
  });
}

/**
 * The game side of a player's profile: levels, skills, streak, badges and the latest records. Anybody
 * may see it, also of a private account; only a block hides it, so it is not asked for then.
 */
export function usePlayerProgress(userId: string, enabled: boolean = true) {
  return useQuery({
    queryKey: [...PROFILES, userId],
    queryFn: async () =>
      unwrap(await api.GET('/api/v1/players/{userId}/progress', { params: { path: { userId } } })),
    enabled,
  });
}

/** Who follows a player, or whom they follow. Only asked for when the reader may know. */
export function useConnections(userId: string, list: 'followers' | 'following') {
  return useQuery({
    queryKey: [...PLAYERS, list, userId],
    queryFn: async () =>
      unwrap(
        list === 'followers'
          ? await api.GET('/api/v1/players/{userId}/followers', { params: { path: { userId } } })
          : await api.GET('/api/v1/players/{userId}/following', { params: { path: { userId } } })
      ),
  });
}

/**
 * What changes once who follows whom has changed: every list of players, the feeds, and the
 * count of requests.
 */
function graphChanged(): Promise<void> {
  return queryClient.invalidateQueries({ queryKey: SOCIAL });
}

/** Follows a player, or asks to when their account is private. The answer says which it was. */
export async function follow(userId: string): Promise<PlayerPage> {
  const page = unwrap(
    await api.PUT('/api/v1/players/{userId}/follow', { params: { path: { userId } } })
  );
  await graphChanged();
  queryClient.setQueryData(pageKey(userId), page);
  return page;
}

/** Stops following a player, or takes a request back. */
export async function unfollow(userId: string): Promise<void> {
  const page = unwrap(
    await api.DELETE('/api/v1/players/{userId}/follow', { params: { path: { userId } } })
  );
  await graphChanged();
  queryClient.setQueryData(pageKey(userId), page);
}

/** Shows a follower out, or turns down somebody who asked. They are not told. */
export async function removeFollower(userId: string): Promise<void> {
  unwrap(await api.DELETE('/api/v1/players/{userId}/follower', { params: { path: { userId } } }));
  await graphChanged();
}

export async function acceptFollowRequest(userId: string): Promise<void> {
  unwrap(
    await api.PUT('/api/v1/social/follow-requests/{userId}', { params: { path: { userId } } })
  );
  await graphChanged();
}

export async function block(userId: string): Promise<void> {
  unwrap(await api.PUT('/api/v1/players/{userId}/block', { params: { path: { userId } } }));
  await graphChanged();
}

export async function unblock(userId: string): Promise<void> {
  unwrap(await api.DELETE('/api/v1/players/{userId}/block', { params: { path: { userId } } }));
  await graphChanged();
}

/** Who has asked to follow the player. Only a private account gets requests. */
export function useFollowRequests() {
  return useQuery({
    queryKey: REQUESTS,
    queryFn: async () => unwrap(await api.GET('/api/v1/social/follow-requests')),
  });
}

export function useBlocks() {
  return useQuery({
    queryKey: BLOCKS,
    queryFn: async () => unwrap(await api.GET('/api/v1/social/blocks')),
  });
}

/** Whether the player's account is private, and how many ask to follow it. */
export function useSocialSettings() {
  return useQuery({
    queryKey: SETTINGS,
    queryFn: async () => unwrap(await api.GET('/api/v1/social/settings')),
  });
}

export async function setPrivateAccount(privateAccount: boolean): Promise<void> {
  const settings = unwrap(await api.PUT('/api/v1/social/settings', { body: { privateAccount } }));
  await graphChanged();
  queryClient.setQueryData(SETTINGS, settings);
}

/**
 * Switches the posts the player's milestones make by themselves on or off. Who sees the account
 * stays as it is: the backend wants both said, so the first is sent as it stands.
 */
export async function setPostsMilestones(change: {
  privateAccount: boolean;
  postsMilestones: boolean;
}): Promise<void> {
  const settings = unwrap(await api.PUT('/api/v1/social/settings', { body: change }));
  queryClient.setQueryData(SETTINGS, settings);
}

/**
 * Reports a post, a comment or a player, under an id the phone chose (UUIDv7). A reviewer decides,
 * and the reporter reads how it went in their notifications.
 */
export async function report(reportId: string, request: ReportRequest): Promise<void> {
  unwrap(
    await api.PUT('/api/v1/social/reports/{reportId}', {
      params: { path: { reportId } },
      body: request,
    })
  );
}

/** Asks for the feed again, after something the player did may have posted to it. */
export function refreshFeed(): Promise<void> {
  return queryClient.invalidateQueries({ queryKey: FEED });
}
