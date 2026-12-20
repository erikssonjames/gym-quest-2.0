import type { ExerciseHistory, HistorySession } from './api';
import {
  changeSinceFirst,
  describeSeries,
  endsOf,
  formatHistoryDay,
  formatTick,
  seriesOf,
  sessionView,
} from './history';

const NOW = new Date(2026, 10, 29, 12);
const on = (year: number, month: number, day: number) =>
  new Date(year, month - 1, day, 18).toISOString();

const lift = (at: string, kg: number, reps: number, sets = 3): HistorySession => ({
  workoutId: `workout-${at}`,
  at,
  sets,
  volumeKg: kg * reps * sets,
  bests: [
    { measure: 'WEIGHT', value: kg, reps, weightKg: kg },
    { measure: 'ONE_REP_MAX', value: kg + 16, reps, weightKg: kg },
  ],
});

const history = (
  sessions: HistorySession[],
  kind: ExerciseHistory['kind'] = 'WEIGHTS'
): ExerciseHistory => ({ exerciseId: 'exercise-1', exerciseName: 'Bench Press', kind, sessions });

const bench = history([lift(on(2026, 11, 3), 60, 8), lift(on(2026, 11, 24), 65, 5)]);

describe('seriesOf', () => {
  it('has a chart for each measure and for the volume, the earliest session first', () => {
    const series = seriesOf(bench, NOW);
    expect(series.map((one) => one.name)).toEqual([
      'Heaviest set',
      'Estimated one-rep max',
      'Volume in a session',
    ]);
    expect(series[0].points.map((point) => point.value)).toEqual([60, 65]);
    expect(series[0].points[1]).toMatchObject({ amount: '65 kg', detail: '24 Nov · 65 kg × 5' });
    expect(series[2].points[0]).toMatchObject({ amount: '1,440 kg', detail: '3 Nov · 3 sets' });
  });

  it('leaves out what was done once only: added weight, or everything', () => {
    const reps = (at: string, weightKg?: number): HistorySession => ({
      workoutId: at,
      at,
      sets: 2,
      volumeKg: (weightKg ?? 0) * 8,
      bests: [
        ...(weightKg ? [{ measure: 'WEIGHT' as const, value: weightKg, reps: 8, weightKg }] : []),
        { measure: 'REPS', value: 8, reps: 8 },
      ],
    });
    const pullUps = history([reps(on(2026, 11, 3)), reps(on(2026, 11, 10), 5)], 'BODYWEIGHT');
    expect(seriesOf(pullUps, NOW).map((one) => one.of)).toEqual(['REPS']);
    expect(seriesOf(history([bench.sessions[0]]), NOW)).toEqual([]);
  });
});

test('the change is counted from the first session', () => {
  const [weight, , volume] = seriesOf(bench, NOW);
  expect(changeSinceFirst(weight, 0)).toBeUndefined();
  expect(changeSinceFirst(weight, 1)).toBe('+5 kg');
  expect(changeSinceFirst(volume, 1)).toBe('-465 kg');
  const same = history([lift(on(2026, 11, 3), 60, 8), lift(on(2026, 11, 5), 60, 8)]);
  expect(changeSinceFirst(seriesOf(same, NOW)[0], 1)).toBe('No change');
});

test('the year is said when it is not the only one', () => {
  expect(formatHistoryDay(on(2026, 11, 24), NOW)).toBe('24 Nov');
  expect(formatHistoryDay(on(2025, 11, 28), NOW)).toBe('28 Nov 2025');
  expect(endsOf(seriesOf(bench, NOW)[0])).toEqual({ from: '3 Nov', to: '24 Nov' });
  const long = history([lift(on(2025, 12, 3), 60, 8), lift(on(2026, 1, 5), 65, 5)]);
  expect(endsOf(seriesOf(long, NOW)[0])).toEqual({ from: '3 Dec 2025', to: '5 Jan 2026' });
});

test('a chart can be read out', () => {
  expect(describeSeries(seriesOf(bench, NOW)[0])).toBe(
    'Heaviest set over 2 sessions: 60 kg on 3 Nov, 65 kg on 24 Nov.'
  );
});

test('the numbers at the side are short', () => {
  expect(formatTick('kg', 62.5)).toBe('62.5 kg');
  expect(formatTick('seconds', 90)).toBe('1:30');
  expect(formatTick('reps', 12)).toBe('12');
});

describe('sessionView', () => {
  it('says the best set, and all the charts show of the session', () => {
    expect(sessionView(bench.sessions[1], NOW)).toEqual({
      title: '65 kg × 5',
      subtitle: '3 sets · 975 kg · est. max 81 kg',
    });
  });

  it('leads with reps or a hold where the exercise is about those', () => {
    const session: HistorySession = {
      workoutId: 'workout-1',
      at: on(2026, 11, 24),
      sets: 2,
      volumeKg: 50,
      bests: [
        { measure: 'WEIGHT', value: 10, reps: 5, weightKg: 10 },
        { measure: 'REPS', value: 12, reps: 12 },
      ],
    };
    expect(sessionView(session, NOW)).toEqual({
      title: '12 reps',
      subtitle: '2 sets · most added 10 kg · 50 kg',
    });
    const hold = { ...session, volumeKg: 0, bests: [{ measure: 'SECONDS' as const, value: 95 }] };
    expect(sessionView(hold, NOW)).toEqual({ title: '1 min 35 s', subtitle: '2 sets' });
  });

  it('says the day where the tile in front of the row does not', () => {
    const subtitle = (at: string) => sessionView(lift(at, 60, 8), NOW).subtitle;
    expect(subtitle(on(2026, 11, 28))).toMatch(/^Yesterday · 3 sets/);
    expect(subtitle(on(2025, 11, 24))).toMatch(/^24 Nov 2025 · 3 sets/);
  });
});
