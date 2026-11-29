import type { Badge, Quest, QuestBoard } from './api';
import {
  badgeView,
  earlierQuestView,
  metricIcon,
  progressLabel,
  questKey,
  questView,
  readyCount,
  skillQuestStanding,
  withQuest,
} from './labels';

const quest = (over: Partial<Quest> = {}): Quest => ({
  id: 'daily-sets-12',
  kind: 'DAILY',
  period: '2026-11-28',
  title: 'Complete 12 sets today',
  metric: 'SETS',
  progress: 4,
  target: 12,
  xp: 80,
  state: 'OPEN',
  ...over,
});

const skillQuest = (over: Partial<Quest> = {}): Quest =>
  quest({
    id: 'skill-pull-up-1',
    kind: 'SKILL',
    period: undefined,
    title: 'One strict pull-up',
    metric: undefined,
    progress: 0,
    target: 1,
    xp: 500,
    ...over,
  });

const submission = (status: 'PENDING' | 'APPROVED' | 'REJECTED') => ({
  id: 's1',
  videoId: 'v1',
  status,
  createdAt: '2026-11-28T10:00:00Z',
});

const board = (over: Partial<QuestBoard> = {}): QuestBoard => ({
  streakWeeks: 2,
  today: { period: '2026-11-28', endsAt: '2026-11-28T23:00:00Z', quests: [quest()] },
  week: {
    period: '2026-11-23',
    endsAt: '2026-11-29T23:00:00Z',
    quests: [quest({ id: 'weekly-days-3', kind: 'WEEKLY', period: '2026-11-23', metric: 'TRAINING_DAYS' })],
  },
  earlier: [],
  journey: { done: 1, total: 8, quests: [quest({ id: 'journey-days-3', kind: 'JOURNEY', period: undefined })] },
  skill: [skillQuest()],
  ...over,
});

describe('progressLabel', () => {
  it('writes the numbers with the unit of what is counted', () => {
    expect(progressLabel('SETS', 4, 8)).toBe('4 / 8 sets');
    expect(progressLabel('WORKOUTS', 0, 1)).toBe('0 / 1 workout');
    expect(progressLabel('REPS', 1250, 5000)).toBe('1,250 / 5,000 reps');
    expect(progressLabel('TRAINING_DAYS', 2, 3)).toBe('2 / 3 days');
    expect(progressLabel('SKILLS_TRAINED', 1, 4)).toBe('1 / 4 skills');
    expect(progressLabel('STREAK_WEEKS', 3, 4)).toBe('3 / 4 weeks');
  });

  it('writes held time as time', () => {
    expect(progressLabel('HOLD_SECONDS', 45, 120)).toBe('45 s / 2 min');
  });

  it('still writes the numbers of something this build has never seen', () => {
    expect(progressLabel('KILOMETRES' as never, 2, 5)).toBe('2 / 5');
    expect(progressLabel(undefined, 0, 1)).toBe('0 / 1');
    expect(metricIcon('KILOMETRES')).toBe('xp');
  });
});

describe('questView', () => {
  it('turns a quest into what its card takes', () => {
    expect(questView(quest())).toEqual({
      icon: 'countSets',
      title: 'Complete 12 sets today',
      progress: 4 / 12,
      progressLabel: '4 / 12 sets',
      xp: 80,
      state: 'open',
    });
    expect(questView(quest({ progress: 12, state: 'CLAIMABLE' })).state).toBe('claimable');
    expect(questView(quest({ progress: 12, state: 'CLAIMED' })).state).toBe('claimed');
  });

  it('says where a skill quest stands instead of counting', () => {
    expect(questView(skillQuest()).icon).toBe('video');
    expect(questView(skillQuest({ rewardSkill: 'PULL' })).icon).toBe('skillPull');
    expect(questView(quest({ rewardSkill: 'PUSH' })).icon).toBe('countSets');
    expect(skillQuestStanding(skillQuest())).toBe('Proven with a video');
    expect(skillQuestStanding(skillQuest({ submission: submission('PENDING') }))).toBe('Waiting for a reviewer');
    expect(skillQuestStanding(skillQuest({ submission: submission('REJECTED') }))).toBe('Video turned down');
    expect(
      skillQuestStanding(skillQuest({ progress: 1, state: 'CLAIMABLE', submission: submission('APPROVED') }))
    ).toBe('Video accepted');
  });

  it('says which day a quest of an earlier day was for', () => {
    const now = new Date(2026, 10, 28, 9);
    expect(earlierQuestView(quest({ period: '2026-11-27', progress: 12 }), now).progressLabel).toBe(
      'Yesterday · 12 / 12 sets'
    );
    expect(earlierQuestView(quest({ period: '2026-11-25', progress: 12 }), now).progressLabel).toBe(
      '25 Nov · 12 / 12 sets'
    );
    expect(
      earlierQuestView(quest({ kind: 'WEEKLY', period: '2026-11-16', progress: 12 }), now).progressLabel
    ).toBe('Last week · 12 / 12 sets');
  });
});

describe('badgeView', () => {
  const badge = (over: Partial<Badge> = {}): Badge => ({
    id: 'frequent-lifter',
    name: 'Frequent Lifter',
    detail: 'Workouts finished.',
    metric: 'WORKOUTS',
    tier: 1,
    tiers: 7,
    progress: 12,
    target: 25,
    xp: 250,
    ...over,
  });

  it('shows progress towards the next tier', () => {
    expect(badgeView(badge())).toEqual({
      icon: 'countWorkouts',
      name: 'Frequent Lifter',
      tier: 1,
      tiers: 7,
      progress: 12 / 25,
      progressLabel: '12 / 25 workouts',
    });
  });

  it('leads a badge for one skill with that skill, and any other with what it counts', () => {
    expect(badgeView(badge({ id: 'push-specialist', metric: 'SETS', tiers: 4 })).icon).toBe('skillPush');
    expect(badgeView(badge({ id: 'set-collector', metric: 'SETS' })).icon).toBe('countSets');
    expect(badgeView(badge({ id: 'a-badge-of-next-year', metric: 'REPS' })).icon).toBe('countReps');
  });

  it('has nothing left to show once every tier is held', () => {
    const maxed = badgeView(badge({ tier: 7, progress: 1200, target: undefined, xp: undefined }));
    expect(maxed.progress).toBe(1);
    expect(maxed.progressLabel).toBeUndefined();
  });
});

describe('the board', () => {
  it('tells a daily quest of one day from the same quest on another', () => {
    expect(questKey(quest())).not.toBe(questKey(quest({ period: '2026-11-27' })));
    expect(questKey(skillQuest())).toBe('skill-pull-up-1:');
  });

  it('counts the rewards that wait', () => {
    expect(readyCount(board())).toBe(0);
    expect(
      readyCount(
        board({
          earlier: [quest({ period: '2026-11-27', progress: 12, state: 'CLAIMABLE' })],
          skill: [skillQuest({ progress: 1, state: 'CLAIMABLE' })],
        })
      )
    ).toBe(2);
  });

  it('replaces one quest where it stands and leaves the rest', () => {
    const before = board();
    const claimed = quest({ id: 'journey-days-3', kind: 'JOURNEY', period: undefined, state: 'CLAIMED' });
    const after = withQuest(before, claimed);

    expect(after.journey.quests).toEqual([claimed]);
    expect(after.journey.done).toBe(1);
    expect(after.today).toEqual(before.today);
    expect(after.skill).toEqual(before.skill);
  });
});
