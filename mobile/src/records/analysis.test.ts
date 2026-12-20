// The thresholds are data of the backend. The rules its tests run on are the ones in force.
import rules from '../../../backend/src/test/resources/records/rules.json';

import {
  COUNTED,
  countChange,
  describeDays,
  figureView,
  inBodyOrder,
  muscleName,
  muscleSessions,
  muscleSets,
  plateauView,
  recordStepView,
  trendView,
} from './analysis';
import type { MuscleAnalysis } from './api';

const NOW = new Date(2026, 11, 20, 12);

test('the explanations name the numbers the backend counts with', () => {
  const { analysis, estimate } = rules;
  expect(COUNTED).toEqual({
    estimateReps: estimate.maxReps,
    workingSetPercent: analysis.workingSetPercent,
    trendSessions: analysis.trendSessions,
    trendDays: analysis.trendDays,
    plateauSessions: analysis.plateauSessions,
    plateauDays: analysis.plateauDays,
  });
});

describe('a number next to what it was', () => {
  it('says how far apart the two are, and the share', () => {
    expect(
      figureView({ metric: 'ONE_REP_MAX', value: 102, before: 95, change: 7, percent: 7.4 })
    ).toEqual({
      title: 'Estimated one-rep max',
      before: 'Before: 95 kg',
      amount: '102 kg',
      change: '+7 kg (+7.4%)',
    });
    expect(
      figureView({ metric: 'SESSION_MINUTES', value: 60, before: 75, change: -15, percent: -20 })
    ).toMatchObject({ amount: '1 h', change: '-15 min (-20%)' });
    expect(
      figureView({ metric: 'SESSIONS_PER_WEEK', value: 2.5, before: 2.5, change: 0, percent: 0 })
    ).toMatchObject({ amount: '2.5', change: 'No change' });
  });

  it('gives no share of nothing', () => {
    expect(figureView({ metric: 'SETS', value: 12, before: 0, change: 12 })).toMatchObject({
      before: 'Before: 0',
      change: '+12',
    });
  });

  it('keeps what was never measured apart from zero', () => {
    expect(figureView({ metric: 'AVERAGE_WEIGHT', value: 60 })).toMatchObject({
      before: 'Before: no data',
      amount: '60 kg',
      change: undefined,
    });
    expect(figureView({ metric: 'HEAVIEST', before: 60 })).toMatchObject({
      amount: 'No data',
      change: undefined,
    });
    expect(figureView({ metric: 'SESSIONS', value: 0, before: 0, change: 0 }).amount).toBe('0');
  });

  it('names added weight where the exercise is done with the body', () => {
    expect(figureView({ metric: 'HEAVIEST', value: 10 }, 'BODYWEIGHT').title).toBe(
      'Most weight added'
    );
  });
});

describe('where an exercise is going', () => {
  const trend = { measure: 'ONE_REP_MAX', sessions: 9 } as const;

  it('is an estimate, and says what it is made of', () => {
    expect(trendView({ ...trend, direction: 'UP', perMonth: 2.5 })).toEqual({
      title: 'Up about 2.5 kg a month',
      line: 'An estimate from 9 sessions, by the estimated one-rep max of each.',
    });
    expect(trendView({ ...trend, direction: 'DOWN', perMonth: -1 }).title).toBe(
      'Down about 1 kg a month'
    );
    expect(trendView({ measure: 'REPS', sessions: 5, direction: 'UP', perMonth: 1.5 }).title).toBe(
      'Up about 1.5 reps a month'
    );
    expect(
      trendView({ measure: 'SECONDS', sessions: 5, direction: 'UP', perMonth: 4.2 }).title
    ).toBe('Up about 4.2 s a month');
    expect(trendView({ ...trend, direction: 'LEVEL', perMonth: 0.1 }).title).toBe('About the same');
  });

  it('is nothing yet with too few sessions', () => {
    expect(trendView({ measure: 'ONE_REP_MAX', sessions: 1, direction: 'TOO_FEW' })).toEqual({
      title: 'Too early to say',
      line: 'It takes 4 sessions over 14 days or more. This period has 1 session to go by.',
    });
  });
});

test('a plateau says what still stands, and for how many sessions', () => {
  const plateau = {
    measure: 'REPS',
    best: 12,
    reachedOn: '2026-11-03',
    sessions: 6,
    workoutId: 'workout-1',
  } as const;
  expect(plateauView(plateau, NOW)).toEqual({
    title: 'No new best in 6 sessions',
    line: 'Your best is still 12 reps, from 3 Nov.',
  });
});

test('a record says what it beat, and the first that it was the first', () => {
  const step = {
    measure: 'ONE_REP_MAX',
    value: 80,
    reps: 10,
    weightKg: 60,
    workoutId: 'workout-1',
    at: NOW.toISOString(),
  } as const;
  expect(recordStepView(step, 'WEIGHTS')).toEqual({
    title: '80 kg',
    subtitle: 'Estimated one-rep max · the first · 60 kg × 10',
  });
  expect(recordStepView({ ...step, previous: 77.5 }, 'WEIGHTS').subtitle).toMatch(
    /· \+2\.5 kg ·/
  );
});

describe('muscles', () => {
  const muscle = (name: string): MuscleAnalysis => ({
    muscle: name as MuscleAnalysis['muscle'],
    directSets: 12,
    indirectSets: 4,
    sessions: 3,
    directSetsBefore: 8,
    indirectSetsBefore: 0,
    sessionsBefore: 2,
    exercises: [],
  });

  it('never have their two kinds of sets added up', () => {
    expect(muscleSets(muscle('CHEST'))).toBe('12 direct sets · 4 indirect');
    expect(muscleSets({ directSets: 1, indirectSets: 0 })).toBe('1 direct set · 0 indirect');
    expect(muscleSessions(muscle('CHEST'))).toBe('Trained directly in 3 sessions, 2 before');
    expect([countChange(12, 8), countChange(0, 3), countChange(2, 2)]).toEqual([
      '+4',
      '-3',
      'No change',
    ]);
  });

  it('are listed from the top of the body, with one nobody has heard of last', () => {
    const listed = inBodyOrder(['NECK', 'CALVES', 'CHEST', 'TRAPS'].map(muscle));
    expect(listed.map((one) => muscleName(one.muscle))).toEqual([
      'Traps',
      'Chest',
      'Calves',
      'Neck',
    ]);
  });
});

test('the days can be read out', () => {
  expect(describeDays([], 5, 0)).toBe('No days trained.');
  expect(describeDays(['2026-12-01', '2026-12-19'], 5, 2)).toBe(
    'Trained on 2 days in 2 of 5 weeks, the last on 19 Dec.'
  );
});
