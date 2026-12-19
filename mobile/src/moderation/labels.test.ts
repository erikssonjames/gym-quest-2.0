import type { Sanction } from './api';
import {
  appealOutcome,
  assessmentLabel,
  canAppeal,
  decisionLabel,
  reviewActions,
  sanctionDates,
  sanctionTitle,
  wasPaid,
} from './labels';

function sanction(overrides: Partial<Sanction> = {}): Sanction {
  return {
    id: '019ab000-0000-7000-8000-000000000001',
    userId: '019ab000-0000-7000-8000-000000000002',
    kind: 'BAN',
    reason: 'Three made-up sessions in a week.',
    imposedAt: new Date(2026, 10, 27, 9).toISOString(),
    ...overrides,
  };
}

const NOW = new Date(2026, 10, 28, 12);

describe('sanctionTitle', () => {
  it('speaks to the player, and about the player to a reviewer', () => {
    expect(sanctionTitle('BAN', 'player')).toBe('Your account is banned');
    expect(sanctionTitle('BAN', 'reviewer')).toBe('Banned');
    expect(sanctionTitle('XP_REVERSAL', 'player')).toBe('The XP of a session was taken back');
    expect(sanctionTitle('LEADERBOARD_EXCLUSION', 'reviewer')).toBe('Left out of leaderboards');
  });
});

describe('sanctionDates', () => {
  it('says since when it applies, or since when it no longer does', () => {
    expect(sanctionDates(sanction(), NOW)).toBe('Since yesterday');
    expect(sanctionDates(sanction({ imposedAt: new Date(2026, 9, 3).toISOString() }), NOW)).toBe('Since 3 Oct');
    expect(sanctionDates(sanction({ liftedAt: new Date(2026, 10, 28, 8).toISOString() }), NOW)).toBe('Lifted today');
  });
});

describe('the appeal', () => {
  const appeal = { text: 'I was testing the app.', submittedAt: new Date(2026, 10, 27, 10).toISOString() };

  it('is open to a player once, while the sanction is in place', () => {
    expect(canAppeal(sanction())).toBe(true);
    expect(canAppeal(sanction({ appeal: { ...appeal, status: 'OPEN' } }))).toBe(false);
    expect(canAppeal(sanction({ appeal: { ...appeal, status: 'REFUSED' } }))).toBe(false);
    expect(canAppeal(sanction({ liftedAt: new Date(2026, 10, 28).toISOString() }))).toBe(false);
  });

  it('is described by where it stands', () => {
    expect(appealOutcome(sanction())).toBeUndefined();
    expect(appealOutcome(sanction({ appeal: { ...appeal, status: 'OPEN' } }))).toBe(
      'Your appeal is waiting for a reviewer.'
    );
    expect(appealOutcome(sanction({ appeal: { ...appeal, status: 'GRANTED' } }))).toBe('Your appeal was granted.');
    expect(appealOutcome(sanction({ appeal: { ...appeal, status: 'REFUSED' } }))).toBe('Your appeal was refused.');
  });
});

describe('reviewActions', () => {
  it('names the two decisions after what is decided', () => {
    expect(reviewActions('HELD_XP').approve).toBe('Pay the XP');
    expect(reviewActions('HELD_XP').refuse).toBe('Turn down');
    expect(reviewActions('APPEAL').approve).toBe('Grant');
    expect(reviewActions('APPEAL').noteLabel).toBe('Answer to the player');
    expect(reviewActions('QUEST_VIDEO').approve).toBe('Accept');
    expect(reviewActions('QUEST_VIDEO').refuseTitle).toBe('Turn this video down?');
    expect(reviewActions('RECORD_VIDEO').name).toBe('Leaderboard');
    expect(reviewActions('RECORD_VIDEO').approve).toBe('Accept');
  });

  it('says whose eyes the note is for', () => {
    expect(reviewActions('HELD_XP').playerReadsNote).toBe(false);
    expect(reviewActions('APPEAL').playerReadsNote).toBe(true);
    expect(reviewActions('QUEST_VIDEO').playerReadsNote).toBe(true);
    expect(reviewActions('RECORD_VIDEO').playerReadsNote).toBe(true);
  });
});

describe('decisionLabel', () => {
  it('says how a review went, by what was decided', () => {
    expect(decisionLabel('HELD_XP', true)).toBe('XP paid');
    expect(decisionLabel('HELD_XP', false)).toBe('Turned down');
    expect(decisionLabel('APPEAL', true)).toBe('Appeal granted');
    expect(decisionLabel('REPORT', false)).toBe('Report dismissed');
    expect(decisionLabel('RECORD_VIDEO', true)).toBe('Video accepted');
  });

  it('has words for a kind of review this build does not know', () => {
    expect(decisionLabel('SOMETHING_NEW' as never, true)).toBe('Let through');
    expect(decisionLabel('SOMETHING_NEW' as never, false)).toBe('Turned down');
  });
});

describe('a session in a player record', () => {
  it('has XP to take back only if it was paid', () => {
    expect(wasPaid('CLEAR')).toBe(true);
    expect(wasPaid('FLAGGED')).toBe(true);
    expect(wasPaid('APPROVED')).toBe(true);
    expect(wasPaid('HELD')).toBe(false);
    expect(wasPaid('REJECTED')).toBe(false);
    expect(wasPaid('REVOKED')).toBe(false);
  });

  it('is labelled by where it stands with the check', () => {
    expect(assessmentLabel('HELD')).toBe('XP held');
    expect(assessmentLabel('REVOKED')).toBe('XP taken back');
  });
});
