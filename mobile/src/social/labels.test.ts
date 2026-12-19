import type { PlayerCard, PlayerPage, Post } from './api';
import {
  cardDetail,
  commentCount,
  followAction,
  hiddenReason,
  playerName,
  playerStanding,
  postByline,
  postIcon,
  postLink,
  reactionCount,
  recordLine,
  sharedWorkout,
} from './labels';

const NOW = new Date(2026, 10, 28, 12);

function card(overrides: Partial<PlayerCard> = {}): PlayerCard {
  return {
    id: '019ab000-0000-7000-8000-000000000001',
    username: 'iron_ida',
    face: {},
    level: 12,
    rankId: 'bronze',
    rankName: 'Bronze',
    relation: 'NONE',
    me: false,
    ...overrides,
  };
}

function page(overrides: Partial<PlayerPage> = {}): PlayerPage {
  return {
    ...card(),
    followsMe: false,
    blocked: false,
    privateAccount: false,
    visible: true,
    followers: 3,
    following: 5,
    ...overrides,
  };
}

function post(overrides: Partial<Post> = {}): Post {
  return {
    id: '019ab000-0000-7000-8000-000000000010',
    kind: 'REWARD',
    author: card(),
    occurredAt: new Date(2026, 10, 27, 18).toISOString(),
    headline: 'Earned the badge Iron Will, tier 2',
    lines: [],
    reactions: [{ kind: 'FIRE', count: 2 }],
    comments: 0,
    mine: false,
    ...overrides,
  };
}

describe('playerName and playerStanding', () => {
  it('shows the username, and a word for a player without one', () => {
    expect(playerName(card())).toBe('@iron_ida');
    expect(playerName(card({ username: undefined }))).toBe('A player');
  });

  it('puts the level before the rank', () => {
    expect(playerStanding(card())).toBe('Level 12 · Bronze');
  });
});

describe('cardDetail', () => {
  it('adds how the reader stands to the player', () => {
    expect(cardDetail(card())).toBe('Level 12 · Bronze');
    expect(cardDetail(card({ relation: 'FOLLOWING' }))).toBe('Level 12 · Bronze · Following');
    expect(cardDetail(card({ relation: 'REQUESTED' }))).toBe('Level 12 · Bronze · Requested');
    expect(cardDetail(card({ me: true }))).toBe('Level 12 · Bronze · You');
  });
});

describe('followAction', () => {
  it('offers to follow, and says when the reader does or has asked', () => {
    expect(followAction('NONE')).toEqual({ label: 'Follow', following: false });
    expect(followAction('FOLLOWING')).toEqual({ label: 'Following', following: true });
    expect(followAction('REQUESTED')).toEqual({ label: 'Requested', following: true });
  });
});

describe('hiddenReason', () => {
  it('says nothing about a page the reader may read', () => {
    expect(hiddenReason(page())).toBeUndefined();
  });

  it('says why the posts are not shown', () => {
    expect(hiddenReason(page({ visible: false, privateAccount: true }))).toBe(
      'This account is private. Follow it to see its posts.'
    );
    expect(hiddenReason(page({ visible: false, privateAccount: true, relation: 'REQUESTED' }))).toBe(
      'This account is private. Your request to follow it is waiting.'
    );
    expect(hiddenReason(page({ visible: false, blocked: true }))).toBe(
      'You have blocked this player. Neither of you sees the other.'
    );
  });
});

describe('posts', () => {
  it('gives a post about XP the colour of a reward, and a session the player own colour', () => {
    expect(postIcon('LEVEL')).toEqual({ name: 'rank', tone: 'xp' });
    expect(postIcon('REWARD')).toEqual({ name: 'xp', tone: 'xp' });
    expect(postIcon('WORKOUT')).toEqual({ name: 'session', tone: 'primary' });
    expect(postIcon('RECORD')).toEqual({ name: 'personalRecord', tone: 'record' });
    expect(postIcon('LEADERBOARD')).toEqual({ name: 'leaderboard', tone: 'record' });
  });

  it('writes who the author is and the day under their name', () => {
    expect(postByline(post(), NOW)).toBe('Level 12 · Bronze · Yesterday');
  });

  it('leads from a place on a leaderboard to its video', () => {
    const place = post({ kind: 'LEADERBOARD', boardId: 'deadlift', submissionId: 'submission-1' });
    expect(postLink(place)).toEqual({
      label: 'Watch the video',
      href: {
        pathname: '/record-video',
        params: { board: 'deadlift', submission: 'submission-1', player: place.author.id },
      },
    });
  });

  it('leads from a shared session to the session, for its owner only', () => {
    expect(postLink(post({ kind: 'WORKOUT', workoutId: 'workout-1', mine: true }))).toEqual({
      label: 'Open the session',
      href: { pathname: '/sessions/[id]', params: { id: 'workout-1' } },
    });
    // The backend leaves the session out for everybody else.
    expect(postLink(post({ kind: 'WORKOUT' }))).toBeUndefined();
    expect(postLink(post())).toBeUndefined();
  });

  it('counts the reactions of one kind', () => {
    expect(reactionCount(post(), 'FIRE')).toBe(2);
    expect(reactionCount(post(), 'STRONG')).toBe(0);
  });

  it('invites the first comment, and counts the ones that are there', () => {
    expect(commentCount(0)).toBe('Comment');
    expect(commentCount(1)).toBe('1 comment');
    expect(commentCount(12)).toBe('12 comments');
  });
});

describe('sharedWorkout', () => {
  const lines = ['50 min, 24 sets, 10,560 kg lifted', 'Bench Press, 6 sets', 'Dip, Weighted, 1 set'];

  it('is what the backend sends', () => {
    const workout = { minutes: 5, sets: 1, exercises: [{ name: 'Plank', sets: 1 }], moreExercises: 0 };
    expect(sharedWorkout(post({ kind: 'WORKOUT', lines, workout }))).toBe(workout);
  });

  it('is read out of the sentences of a post from before that', () => {
    expect(sharedWorkout(post({ kind: 'WORKOUT', lines: [...lines, 'and 2 more exercises'] }))).toEqual({
      minutes: 50,
      sets: 24,
      volumeKg: 10560,
      exercises: [
        { name: 'Bench Press', sets: 6 },
        { name: 'Dip, Weighted', sets: 1 },
      ],
      moreExercises: 2,
    });
    expect(sharedWorkout(post({ kind: 'WORKOUT', lines: ['1 min, 1 set'] }))).toEqual({
      minutes: 1,
      sets: 1,
      volumeKg: undefined,
      exercises: [],
      moreExercises: 0,
    });
  });

  it('leaves sentences it does not know to be shown as they are', () => {
    expect(sharedWorkout(post({ kind: 'WORKOUT', lines: ['Trained hard'] }))).toBeUndefined();
    expect(sharedWorkout(post({ kind: 'WORKOUT', lines: [lines[0], 'A great day'] }))).toBeUndefined();
    expect(sharedWorkout(post({ kind: 'REWARD', lines }))).toBeUndefined();
  });
});

describe('recordLine', () => {
  it('takes a record apart into the exercise, the set and what it beat', () => {
    expect(recordLine('Bench Press: 70 kg for 8 reps, up from 60 kg')).toEqual({
      title: 'Bench Press',
      amount: '70 kg for 8 reps',
      before: 'up from 60 kg',
    });
    expect(recordLine('Dead Hang: 1 min 35 s')).toMatchObject({ amount: '1 min 35 s', before: undefined });
    expect(recordLine('And 3 more')).toEqual({ title: 'And 3 more' });
  });
});
