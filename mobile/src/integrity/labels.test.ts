import type { WorkoutCheck } from './api';
import { describeCounting } from './labels';

function check(status: WorkoutCheck['status'], ...messages: string[]): WorkoutCheck {
  return {
    workoutId: '019ab000-0000-7000-8000-000000000001',
    status,
    logging: 'LIVE',
    notes: messages.map((message) => ({ rule: 'LOAD_JUMP', severity: 'SEVERE', message })),
  };
}

describe('describeCounting', () => {
  it('has nothing to say about most sessions', () => {
    expect(describeCounting(check('CLEAR'), undefined)).toEqual([]);
    expect(describeCounting(null, undefined)).toEqual([]);
    expect(describeCounting(undefined, 0)).toEqual([]);
  });

  it('says where the XP stands with the review before what was noted', () => {
    expect(describeCounting(check('HELD', 'Bench Press went up a lot.'), undefined)).toEqual([
      'The XP of this session is held until someone has reviewed it.',
      'Bench Press went up a lot.',
    ]);
    expect(describeCounting(check('APPROVED', 'Bench Press went up a lot.'), undefined)[0]).toBe(
      'This session was reviewed, and its XP was paid.'
    );
    expect(describeCounting(check('REJECTED'), undefined)).toEqual([
      'This session was reviewed and not accepted. It earns no XP.',
    ]);
    expect(describeCounting(check('REVOKED'), undefined)).toEqual([
      'A reviewer took back the XP of this session. Your account standing says why.',
    ]);
  });

  it('shows what was noted as it is sent', () => {
    expect(describeCounting(check('FLAGGED', 'Logged afterwards.'), undefined)).toEqual([
      'Logged afterwards.',
    ]);
  });

  it('says what the limit of the day took off', () => {
    expect(describeCounting(check('CLEAR'), 1500)).toEqual([
      'Sessions of one day pay less after the first few thousand XP. That took 1,500 XP off this one.',
    ]);
  });
});
