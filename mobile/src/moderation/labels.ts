import { formatDayInSentence } from '@/lib/format';
import type { IconName } from '@/ui/app-icon';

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

/** How a review reads on the reviewer's screen: what it is called, and the words of deciding it. */
export type ReviewWords = {
  /** What kind of thing it is, in a word or two. */
  name: string;
  icon: IconName;
  approve: string;
  refuse: string;
  /** The question asked before turning it down. */
  refuseTitle: string;
  /** What turning it down means. */
  refusing: string;
  noteLabel: string;
  /** The player gets to read what the reviewer writes. */
  playerReadsNote: boolean;
};

export function reviewActions(kind: Review['kind']): ReviewWords {
  if (kind === 'APPEAL') {
    return {
      name: 'Appeal',
      icon: 'appeal',
      approve: 'Grant',
      refuse: 'Refuse',
      refuseTitle: 'Refuse this appeal?',
      refusing: 'The sanction stays, and the player cannot appeal against it again.',
      noteLabel: 'Answer to the player',
      playerReadsNote: true,
    };
  }
  if (kind === 'QUEST_VIDEO') {
    return {
      name: 'Skill quest',
      icon: 'video',
      approve: 'Accept',
      refuse: 'Turn down',
      refuseTitle: 'Turn this video down?',
      refusing: 'The quest stays open, and the player can hand in another video.',
      noteLabel: 'Answer to the player',
      playerReadsNote: true,
    };
  }
  if (kind === 'RECORD_VIDEO') {
    return {
      name: 'Leaderboard',
      icon: 'leaderboard',
      approve: 'Accept',
      refuse: 'Turn down',
      refuseTitle: 'Turn this video down?',
      refusing: 'The set stays off the leaderboard, and the player can hand in another video.',
      noteLabel: 'Answer to the player',
      playerReadsNote: true,
    };
  }
  if (kind === 'REPORT') {
    return {
      name: 'Report',
      icon: 'report',
      approve: 'Uphold',
      refuse: 'Dismiss',
      refuseTitle: 'Dismiss this report?',
      refusing: 'What was reported stays as it is.',
      noteLabel: 'Note for other reviewers',
      playerReadsNote: false,
    };
  }
  return {
    name: 'Held XP',
    icon: 'held',
    approve: 'Pay the XP',
    refuse: 'Turn down',
    refuseTitle: 'Turn this session down?',
    refusing: 'Its XP is never paid, and the player is trusted less from now on.',
    noteLabel: 'Note for other reviewers',
    playerReadsNote: false,
  };
}

const DECIDED: Record<Review['kind'], [approved: string, refused: string]> = {
  HELD_XP: ['XP paid', 'Turned down'],
  APPEAL: ['Appeal granted', 'Appeal refused'],
  QUEST_VIDEO: ['Video accepted', 'Video turned down'],
  RECORD_VIDEO: ['Video accepted', 'Video turned down'],
  REPORT: ['Report upheld', 'Report dismissed'],
};

/** How a review went, in a few words for somebody who looks back at it. */
export function decisionLabel(kind: Review['kind'], approved: boolean): string {
  // A kind this build has never heard of was still let through or turned down.
  const [yes, no] = DECIDED[kind] ?? ['Let through', 'Turned down'];
  return approved ? yes : no;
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
