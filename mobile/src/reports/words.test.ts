// How many weeks a report averages is data of the backend. The rules its tests run on are the ones in force.
import rules from '../../../backend/src/test/resources/records/rules.json';

import type { WeeklyReport } from './api';
import {
  baselineNote,
  comparisonView,
  describeWeeks,
  improvementView,
  levelLine,
  milestoneViews,
  muscleView,
  plateauView,
  REPORTED,
  shareables,
  sharedAtFirst,
  summaryLine,
  weekName,
  xpSources,
} from './words';

const NOW = new Date(2026, 11, 20, 12);

const REPORT: WeeklyReport = {
  id: 'report-1',
  from: '2026-12-07',
  to: '2026-12-13',
  first: false,
  counts: [
    { count: 'SESSIONS', value: 3 },
    { count: 'TRAINING_DAYS', value: 3 },
    { count: 'SETS', value: 36 },
    { count: 'VOLUME', value: 8640 },
    { count: 'MINUTES', value: 0 },
  ],
  sessions: [],
  xp: {
    total: 1240,
    workouts: 1140,
    quests: 100,
    badges: 0,
    levelBefore: 11,
    level: 12,
    rankId: 'iron',
    rankName: 'Iron',
    skillLevels: [],
  },
  records: [{ workoutId: 'w-1', exerciseId: 'e-1', text: 'Bench Press: 65 kg for 5 reps, up from 60 kg' }],
  quests: [],
  badges: [],
};

const IMPROVEMENT = {
  exerciseId: 'e-1',
  exerciseName: 'Bench Press',
  kind: 'WEIGHTS',
  measure: 'ONE_REP_MAX',
  before: { workoutId: 'w-0', day: '2026-10-20', value: 95 },
  now: { workoutId: 'w-1', day: '2026-12-10', value: 102 },
  percent: 7.4,
  sessions: 9,
} as const;

test('a report averages as many weeks as the backend does', () => {
  expect(REPORTED).toEqual(rules.week);
});

test('a report in the archive says what the week came to', () => {
  expect(weekName(REPORT, NOW)).toBe('7 Dec to 13 Dec');
  expect(summaryLine({ ...REPORT, sessions: 3, xp: 1240, records: 1 })).toBe(
    '3 sessions · 1,240 XP · 1 record'
  );
  expect(summaryLine({ ...REPORT, sessions: 1, xp: 300, records: 0 })).toBe('1 session · 300 XP');
});

describe('a count next to the weeks before', () => {
  it('says what it was and which way it went, and nothing about whether that is good', () => {
    expect(comparisonView({ count: 'SESSIONS', value: 3, lastWeek: 2, average: 3.5 })).toEqual({
      title: 'Sessions',
      amount: '3',
      lines: ['Last week 2, 1 more', 'Average of 4 weeks 3.5, 0.5 less'],
    });
    expect(comparisonView({ count: 'MINUTES', value: 180, lastWeek: 180 }).lines).toEqual([
      'Last week 3 h, the same',
    ]);
    expect(comparisonView({ count: 'MINUTES', value: 46, average: 51.8 }).lines).toEqual([
      'Average of 4 weeks 52 min, 6 min less',
    ]);
    expect(comparisonView({ count: 'VOLUME', value: 2880, lastWeek: 0 }).lines).toEqual([
      'Last week 0 kg, 2,880 kg more',
    ]);
  });

  it('has nothing to say in the first week', () => {
    expect(comparisonView({ count: 'SETS', value: 12 }).lines).toEqual([]);
  });
});

describe('the note on what a week is compared with', () => {
  it('makes the first week the baseline and says when the comparisons come', () => {
    expect(baselineNote({ from: '2026-12-07', first: true }, { averagesFrom: '2027-01-04' })).toBe(
      'This is your first week, the one the next weeks are compared with. From next week on a report shows the week before it, and from the week of 4 Jan the average of 4 weeks as well.'
    );
  });

  it('says when the average comes, until it does', () => {
    expect(baselineNote({ from: '2026-12-14', first: false }, { averagesFrom: '2027-01-04' })).toBe(
      'The average of 4 weeks is shown from the week of 4 Jan on, when there are 4 weeks before it.'
    );
    expect(
      baselineNote({ from: '2027-01-04', first: false }, { averagesFrom: '2027-01-04' })
    ).toBeUndefined();
  });
});

test('an improvement says from where to where, and what it is based on', () => {
  expect(improvementView(IMPROVEMENT, NOW)).toEqual({
    title: 'Bench Press',
    subtitle: '95 kg to 102 kg (+7.4%)',
    line: 'Estimated one-rep max · the best of the last 4 weeks next to the 4 before · 9 sessions, the best on 10 Dec',
  });
});

test('a plateau says what happened, not why', () => {
  expect(
    plateauView(
      {
        exerciseId: 'e-2',
        exerciseName: 'Dip',
        kind: 'BODYWEIGHT',
        measure: 'REPS',
        best: { workoutId: 'w-3', day: '2026-10-13', value: 12 },
        sessions: 5,
      },
      NOW
    )
  ).toEqual({
    title: 'Dip',
    subtitle: 'No new best in 5 sessions. Most reps still 12 reps, from 13 Oct.',
  });
});

test('a muscle has its two kinds of sets apart, and what a week usually had', () => {
  expect(
    muscleView({ muscle: 'CHEST', directSets: 8, indirectSets: 0, averageDirectSets: 6.5 })
  ).toEqual({ title: 'Chest', subtitle: '8 direct sets · 0 indirect · 6.5 direct a week before' });
  expect(muscleView({ muscle: 'TRICEPS', directSets: 0, indirectSets: 4 }).subtitle).toBe(
    '0 direct sets · 4 indirect'
  );
});

test('the days trained are said for who does not see the bars', () => {
  expect(
    describeWeeks([
      { from: '2026-11-30', days: 0 },
      { from: '2026-12-07', days: 3 },
    ])
  ).toBe('Trained in 1 of the last 2 weeks: 0, 3 days, the earliest first.');
});

test('the XP and levels of a week', () => {
  expect(levelLine(REPORT)).toBe('Level 11 to 12 · Iron');
  expect(levelLine({ xp: { ...REPORT.xp, levelBefore: 12 } })).toBe('Level 12 · Iron');
  expect(xpSources(REPORT)).toBe('Workouts 1,140 · Quests 100');
});

test('what is closest, with a bar for a badge', () => {
  expect(
    milestoneViews({
      nextLevel: 13,
      xpToNextLevel: 420,
      skill: { skill: 'PUSH', level: 8, xpToGo: 120 },
      badges: [
        { badgeId: 'b', name: 'Frequent Lifter', metric: 'WORKOUTS', tier: 3, progress: 21, target: 25 },
      ],
    })
  ).toEqual([
    { key: 'level', title: 'Level 13', subtitle: '420 XP to go' },
    { key: 'skill', title: 'Push level 8', subtitle: '120 XP to go' },
    {
      key: 'badge:b',
      title: 'Frequent Lifter, tier 3',
      subtitle: '21 / 25 workouts',
      progress: 0.84,
    },
  ]);
});

describe('what can be shared', () => {
  it('is every statistic of the report, one at a time, and nothing about the player', () => {
    const insights = {
      averagesFrom: '2026-11-02',
      comparisons: [],
      improvements: [IMPROVEMENT],
      muscles: [],
      weeks: [],
      plateaus: [],
      milestones: { nextLevel: 13, xpToNextLevel: 420, badges: [] },
    };
    expect(shareables({ ...REPORT, insights }).map((one) => `${one.label}: ${one.value}`)).toEqual([
      'Sessions: 3',
      'Days trained: 3',
      'Sets: 36',
      'Volume: 8,640 kg',
      'Time trained: 0 s',
      'XP earned: 1,240 XP',
      'Level: Level 11 to 12 · Iron',
      'Personal record: Bench Press: 65 kg for 5 reps, up from 60 kg',
      'Bench Press, estimated one-rep max: 95 kg to 102 kg (+7.4%)',
    ]);
  });

  it('starts with the counts that are not nothing, and the XP', () => {
    expect([...sharedAtFirst(REPORT)]).toEqual([
      'count:SESSIONS',
      'count:TRAINING_DAYS',
      'count:SETS',
      'count:VOLUME',
      'xp',
    ]);
  });
});
