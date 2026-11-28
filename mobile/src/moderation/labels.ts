import { formatDayInSentence } from '@/lib/format';

import type { AssessedWorkout, Review, Sanction, SanctionKind } from './api';

/** What a sanction is, as its player reads it. */
const TO_THE_PLAYER: Record<SanctionKind, string> = {
  XP_REVERSAL: 'The XP of a session was taken back',
  LEADERBOARD_EXCLUSION: 'You are left out of leaderboards',
  BAN: 'Your account is banned',
};

/** The same, as a reviewer reads it on a player's page. */
const TO_A_REVIEWER: Record<SanctionKind, string> = {
  XP_REVERSAL: 'XP of a session taken back',
  LEADERBOARD_EXCLUSION: 'Left out of leaderboards',
  BAN: 'Banned',
};

export function sanctionTitle(kind: SanctionKind, reader: 'player' | 'reviewer'): string {
  return (reader === 'player' ? TO_THE_PLAYER : TO_A_REVIEWER)[kind];
}

/** Since when a sanction has applied, or since when it no longer does. */
export function sanctionDates(sanction: Sanction, now: Date = new Date()): string {
  return sanction.liftedAt
    ? `Lifted ${formatDayInSentence(sanction.liftedAt, now)}`
    : `Since ${formatDayInSentence(sanction.imposedAt, now)}`;
}

/**
 * Where an appeal stands, in a sentence for the player. Undefined while they have not appealed.
 * The reviewer's own answer, if they wrote one, is shown next to it.
 */
export function appealOutcome(sanction: Sanction): string | undefined {
  switch (sanction.appeal?.status) {
    case 'OPEN':
      return 'Your appeal is waiting for a reviewer.';
    case 'GRANTED':
      return 'Your appeal was granted.';
    case 'REFUSED':
      return 'Your appeal was refused.';
    default:
      return undefined;
  }
}

/** Whether the player can still appeal: the sanction is in place and they have not done so. */
export function canAppeal(sanction: Sanction): boolean {
  return !sanction.liftedAt && !sanction.appeal;
}

/** The words on the two buttons of a review, and what turning it down means. */
export function reviewActions(kind: Review['kind']): {
  approve: string;
  refuse: string;
  refusing: string;
  noteLabel: string;
} {
  if (kind === 'APPEAL') {
    return {
      approve: 'Grant',
      refuse: 'Refuse',
      refusing: 'The sanction stays, and the player cannot appeal against it again.',
      noteLabel: 'Answer to the player',
    };
  }
  return {
    approve: 'Pay the XP',
    refuse: 'Turn down',
    refusing: 'Its XP is never paid, and the player is trusted less from now on.',
    noteLabel: 'Note for other reviewers',
  };
}

const STATUS: Record<AssessedWorkout['status'], string> = {
  CLEAR: 'Paid',
  FLAGGED: 'Paid, with notes',
  HELD: 'XP held',
  APPROVED: 'Paid after review',
  REJECTED: 'Turned down',
  REVOKED: 'XP taken back',
  UNSEEN: 'Not looked at',
};

/** Where a session stands with the plausibility check, in a few words for a reviewer. */
export function assessmentLabel(status: AssessedWorkout['status']): string {
  return STATUS[status];
}

/** Only a session that was paid has XP to take back. */
export function wasPaid(status: AssessedWorkout['status']): boolean {
  return status === 'CLEAR' || status === 'FLAGGED' || status === 'APPROVED';
}
