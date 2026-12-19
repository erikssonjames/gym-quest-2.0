import type { LeaderboardEntry, LeaderboardSummary, PersonalRecord, RecordSubmission, WorkoutRecord } from './api';
import {
  boardStanding,
  brokenRecordView,
  canHandIn,
  describeSource,
  entryView,
  formatAmount,
  improvement,
  kindIcon,
  measureName,
  rankedBy,
  recordView,
} from './labels';

const NOW = new Date(2026, 10, 29, 12);
const TODAY = new Date(2026, 10, 29, 9).toISOString();
const EARLIER = new Date(2026, 10, 24, 18).toISOString();

const record = (over: Partial<PersonalRecord> = {}): PersonalRecord => ({
  measure: 'WEIGHT',
  value: 65,
  reps: 5,
  weightKg: 65,
  workoutId: 'workout-1',
  achievedAt: EARLIER,
  ...over,
});

const submission = (over: Partial<RecordSubmission> = {}): RecordSubmission => ({
  id: 'submission-1',
  workoutId: 'workout-1',
  videoId: 'video-1',
  status: 'APPROVED',
  value: 150,
  reps: 1,
  weightKg: 150,
  achievedAt: EARLIER,
  createdAt: EARLIER,
  ...over,
});

const board = (over: Partial<LeaderboardSummary> = {}): LeaderboardSummary => ({
  id: 'deadlift',
  exerciseId: 'exercise-1',
  measure: 'WEIGHT',
  standard: 'One repetition from the floor.',
  ...over,
});

describe('formatAmount', () => {
  it('writes each measure in its own unit', () => {
    expect(formatAmount('WEIGHT', 62.5)).toBe('62.5 kg');
    expect(formatAmount('ONE_REP_MAX', 80)).toBe('80 kg');
    expect(formatAmount('REPS', 12)).toBe('12 reps');
    expect(formatAmount('REPS', 1)).toBe('1 rep');
    expect(formatAmount('SECONDS', 95)).toBe('1 min 35 s');
  });
});

describe('measureName', () => {
  it('names what a record is of', () => {
    expect(measureName('WEIGHT', 'WEIGHTS')).toBe('Heaviest set');
    expect(measureName('WEIGHT', 'BODYWEIGHT')).toBe('Most weight added');
    expect(measureName('ONE_REP_MAX', 'WEIGHTS')).toBe('Estimated one-rep max');
    expect(measureName('REPS', 'BODYWEIGHT')).toBe('Most reps');
    expect(measureName('SECONDS', 'HOLD')).toBe('Longest hold');
  });

  it('still names a measure this build has never seen', () => {
    expect(measureName('DISTANCE' as never)).toBe('Record');
  });
});

describe('rankedBy', () => {
  it('says what a board ranks by', () => {
    expect(rankedBy('WEIGHT')).toBe('Heaviest single lift');
    expect(rankedBy('REPS')).toBe('Most reps in one set');
    expect(rankedBy('SECONDS')).toBe('Longest hold');
  });
});

describe('kindIcon', () => {
  it('is the icon of what a set records', () => {
    expect(kindIcon('WEIGHTS')).toBe('exerciseWeights');
    expect(kindIcon('BODYWEIGHT')).toBe('exerciseBodyweight');
    expect(kindIcon('HOLD')).toBe('exerciseHold');
    expect(kindIcon(undefined)).toBe('personalRecord');
  });
});

describe('describeSource', () => {
  it('names the set behind a weight or an estimate', () => {
    expect(describeSource('WEIGHT', { weightKg: 65, reps: 5 })).toBe('65 kg × 5');
    expect(describeSource('ONE_REP_MAX', { weightKg: 60, reps: 10 })).toBe('60 kg × 10');
  });

  it('only mentions weight next to reps or a hold when some was added', () => {
    expect(describeSource('REPS', { reps: 12 })).toBeUndefined();
    expect(describeSource('REPS', { reps: 6, weightKg: 10 })).toBe('+10 kg');
    expect(describeSource('SECONDS', { seconds: 60 })).toBeUndefined();
    expect(describeSource('SECONDS', { seconds: 60, weightKg: 20 })).toBe('+20 kg');
  });
});

describe('a record a workout set', () => {
  const broken: WorkoutRecord = {
    exerciseId: 'exercise-1',
    exerciseName: 'Bench Press',
    kind: 'WEIGHTS',
    measure: 'WEIGHT',
    value: 65,
    reps: 5,
    weightKg: 65,
    previous: 60,
  };

  it('says by how much the old one fell', () => {
    expect(improvement(broken)).toBe('+5 kg');
    expect(improvement({ ...broken, measure: 'REPS', value: 12, previous: 10 })).toBe('+2 reps');
    expect(improvement({ ...broken, measure: 'SECONDS', value: 75, previous: 60 })).toBe('+15 s');
    expect(improvement({ ...broken, measure: 'ONE_REP_MAX', value: 80, previous: 76.5 })).toBe('+3.5 kg');
  });

  it('is a row with the exercise, what fell, and the new amount', () => {
    expect(brokenRecordView(broken)).toEqual({
      icon: 'personalRecord',
      title: 'Bench Press',
      detail: 'Heaviest set · +5 kg',
      amount: '65 kg',
    });
  });
});

describe('recordView', () => {
  it('is a row with the measure, the set and the day', () => {
    expect(recordView(record(), 'WEIGHTS', NOW)).toEqual({
      icon: 'exerciseWeights',
      title: 'Heaviest set',
      detail: '65 kg × 5 · 24 Nov',
      amount: '65 kg',
    });
  });

  it('sets a lift next to the lifter when the backend says how many times their weight it is', () => {
    expect(recordView(record({ timesBodyweight: 1.25 }), 'WEIGHTS', NOW).detail).toBe(
      '65 kg × 5 · 1.25× body weight · 24 Nov'
    );
  });

  it('leaves the set out when the amount says it all', () => {
    const reps = record({ measure: 'REPS', value: 12, reps: 12, weightKg: undefined, achievedAt: TODAY });
    expect(recordView(reps, 'BODYWEIGHT', NOW)).toEqual({
      icon: 'exerciseBodyweight',
      title: 'Most reps',
      detail: 'Today',
      amount: '12 reps',
    });
  });
});

describe('entryView', () => {
  const entry: LeaderboardEntry = {
    rank: 2,
    submissionId: 'submission-1',
    userId: 'user-1',
    username: 'iron_ida',
    face: {},
    value: 150,
    reps: 1,
    weightKg: 150,
    achievedAt: EARLIER,
    me: false,
  };

  it('is a place with its name, set and amount', () => {
    expect(entryView(entry, 'WEIGHT', NOW)).toEqual({
      rank: 2,
      name: 'iron_ida',
      detail: '150 kg × 1 · 24 Nov',
      amount: '150 kg',
      me: false,
    });
  });

  it('lists a player without a name as one', () => {
    expect(entryView({ ...entry, username: undefined, me: true }, 'WEIGHT', NOW)).toMatchObject({
      name: 'A player',
      me: true,
    });
  });
});

describe('canHandIn', () => {
  it('needs a set to hand in', () => {
    expect(canHandIn(board(), false)).toBe(false);
    expect(canHandIn(board({ personalBest: record({ value: 150 }) }), false)).toBe(true);
  });

  it('needs that set to beat the entry', () => {
    const entry = submission({ value: 150 });
    expect(canHandIn(board({ entry, personalBest: record({ value: 150 }) }), false)).toBe(false);
    expect(canHandIn(board({ entry, personalBest: record({ value: 152.5 }) }), false)).toBe(true);
  });

  it('waits while a video is with a reviewer', () => {
    const waiting = submission({ status: 'PENDING' });
    expect(canHandIn(board({ submission: waiting, personalBest: record() }), false)).toBe(false);
  });

  it('is open again after a video was turned down', () => {
    const turnedDown = submission({ status: 'REJECTED' });
    expect(canHandIn(board({ submission: turnedDown, personalBest: record() }), false)).toBe(true);
  });

  it('is closed to a player who is left out', () => {
    expect(canHandIn(board({ personalBest: record() }), true)).toBe(false);
  });
});

describe('boardStanding', () => {
  it('says what the board ranks by to somebody who has never done the exercise', () => {
    expect(boardStanding(board(), false)).toBe('Heaviest single lift');
  });

  it('shows the best set of somebody who is not on it', () => {
    expect(boardStanding(board({ personalBest: record({ value: 140 }) }), false)).toBe('Your best: 140 kg');
  });

  it('says so while a video waits', () => {
    const waiting = submission({ status: 'PENDING' });
    expect(boardStanding(board({ submission: waiting, entry: submission() }), false)).toBe(
      'Waiting for a reviewer'
    );
  });

  it('says so when the only video was turned down', () => {
    const turnedDown = submission({ status: 'REJECTED' });
    expect(boardStanding(board({ submission: turnedDown, personalBest: record() }), false)).toBe(
      'Video turned down'
    );
  });

  it('shows the entry, and that there is more to hand in', () => {
    const entry = submission({ value: 150 });
    expect(boardStanding(board({ entry, submission: entry }), false)).toBe('On the board with 150 kg');
    expect(
      boardStanding(board({ entry, submission: entry, personalBest: record({ value: 160 }) }), false)
    ).toBe('On the board with 150 kg · you have done more since');
  });
});
