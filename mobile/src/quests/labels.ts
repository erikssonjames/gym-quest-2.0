import { clampFraction, formatDay, formatDuration, formatNumber, joinMeta } from '@/lib/format';
import { skillOf } from '@/progression/labels';
import type { IconName } from '@/ui/app-icon';

import type { Badge, Metric, Quest, QuestBoard } from './api';

/**
 * How quests and badges read in the app. The backend says what a quest counts and how far the
 * player is; here that becomes an icon, a unit and the plain values the game components take.
 */

/** What a quest card or row needs: the props `QuestCard` and `QuestRow` share. */
export type QuestView = {
  icon: IconName;
  title: string;
  progress: number;
  progressLabel: string;
  xp: number;
  state: 'open' | 'claimable' | 'claimed';
};

/** What a badge row needs: the props of `BadgeRow`. */
export type BadgeView = {
  icon: IconName;
  name: string;
  tier: number;
  tiers: number;
  progress: number;
  progressLabel?: string;
};

// Metrics are data on the backend, so one this build has never seen still gets an icon and a unit.
const METRICS: Record<string, { icon: IconName; unit: [string, string] }> = {
  WORKOUTS: { icon: 'countWorkouts', unit: ['workout', 'workouts'] },
  SETS: { icon: 'countSets', unit: ['set', 'sets'] },
  REPS: { icon: 'countReps', unit: ['rep', 'reps'] },
  HOLD_SECONDS: { icon: 'countHold', unit: ['', ''] },
  TRAINING_DAYS: { icon: 'countDays', unit: ['day', 'days'] },
  SKILLS_TRAINED: { icon: 'countSkills', unit: ['skill', 'skills'] },
  STREAK_WEEKS: { icon: 'countStreak', unit: ['week', 'weeks'] },
};

// A badge that counts the sets of one skill leads with that skill. The backend says what a badge
// counts but not in which skill, so these are found by their id; any other badge, and one this
// build has never seen, leads with what it counts.
const BADGE_ICONS: Record<string, IconName> = {
  'push-specialist': 'skillPush',
  'pull-specialist': 'skillPull',
  'legs-specialist': 'skillLegs',
  'core-specialist': 'skillCore',
};

const STATES = { OPEN: 'open', CLAIMABLE: 'claimable', CLAIMED: 'claimed' } as const;

/** The icon of what a quest or a badge counts. */
export function metricIcon(metric: string | undefined): IconName {
  return (metric && METRICS[metric]?.icon) || 'xp';
}

/** Progress in numbers, with the unit: `4 / 8 sets`, `45 s / 2 min`. */
export function progressLabel(metric: Metric | undefined, progress: number, target: number): string {
  if (metric === 'HOLD_SECONDS') {
    return `${formatDuration(progress)} / ${formatDuration(target)}`;
  }
  const unit = metric ? METRICS[metric]?.unit : undefined;
  const numbers = `${formatNumber(progress)} / ${formatNumber(target)}`;
  return unit ? `${numbers} ${target === 1 ? unit[0] : unit[1]}` : numbers;
}

/**
 * Where a skill quest stands, in a few words. It counts nothing, so this takes the place of the
 * numbers under its title.
 */
export function skillQuestStanding(quest: Quest): string {
  if (quest.state !== 'OPEN') {
    return 'Video accepted';
  }
  switch (quest.submission?.status) {
    case 'PENDING':
      return 'Waiting for a reviewer';
    case 'REJECTED':
      return 'Video turned down';
    default:
      return 'Proven with a video';
  }
}

/** A quest as the quest card and the quest row take it. */
export function questView(quest: Quest): QuestView {
  const skill = quest.kind === 'SKILL';
  return {
    // A skill quest counts nothing: it leads with the skill it is a feat of.
    icon: skill ? (quest.rewardSkill ? skillOf(quest.rewardSkill).icon : 'video') : metricIcon(quest.metric),
    title: quest.title,
    progress: clampFraction(quest.target > 0 ? quest.progress / quest.target : 0),
    progressLabel: skill
      ? skillQuestStanding(quest)
      : progressLabel(quest.metric, quest.progress, quest.target),
    xp: quest.xp,
    state: STATES[quest.state] ?? 'open',
  };
}

/**
 * The same for a quest of a day or a week that is over: its title still says "today" or "this
 * week", so the line under it says which one it was.
 */
export function earlierQuestView(quest: Quest, now: Date = new Date()): QuestView {
  const view = questView(quest);
  const when = quest.kind === 'WEEKLY' ? 'Last week' : quest.period ? formatDay(localDay(quest.period), now) : '';
  return { ...view, progressLabel: joinMeta(when, view.progressLabel) };
}

/**
 * A badge as the badge row takes it. Progress is towards the next tier. Takes the player's own badges
 * and those on somebody's profile, which leave out what a tier pays.
 */
export function badgeView(
  badge: Pick<Badge, 'id' | 'name' | 'metric' | 'tier' | 'tiers' | 'progress' | 'target'>
): BadgeView {
  const maxed = badge.target === undefined;
  return {
    icon: BADGE_ICONS[badge.id] ?? metricIcon(badge.metric),
    name: badge.name,
    tier: badge.tier,
    tiers: badge.tiers,
    progress: maxed ? 1 : clampFraction(badge.progress / (badge.target ?? 1)),
    progressLabel: maxed ? undefined : progressLabel(badge.metric, badge.progress, badge.target ?? 0),
  };
}

/** What tells one quest on the board from another: a daily quest comes back on other days. */
export function questKey(quest: Quest): string {
  return `${quest.id}:${quest.period ?? ''}`;
}

/** The quests whose reward waits to be claimed, over the whole board. */
export function readyQuests(board: QuestBoard): Quest[] {
  return allQuests(board).filter((quest) => quest.state === 'CLAIMABLE');
}

/** How many rewards wait to be claimed. */
export function readyCount(board: QuestBoard): number {
  return readyQuests(board).length;
}

/**
 * The board with one quest replaced by how it stands now, wherever it is listed. A claimed quest
 * stays where it was, so its card can celebrate before the backend's next answer moves things.
 */
export function withQuest(board: QuestBoard, changed: Quest): QuestBoard {
  const key = questKey(changed);
  const swap = (quests: Quest[]) => quests.map((quest) => (questKey(quest) === key ? changed : quest));
  return {
    ...board,
    today: { ...board.today, quests: swap(board.today.quests) },
    week: { ...board.week, quests: swap(board.week.quests) },
    earlier: swap(board.earlier),
    journey: { ...board.journey, quests: swap(board.journey.quests) },
    skill: swap(board.skill),
  };
}

function allQuests(board: QuestBoard): Quest[] {
  return [
    ...board.earlier,
    ...board.today.quests,
    ...board.week.quests,
    ...board.journey.quests,
    ...board.skill,
  ];
}

/** A date the backend sent (`2026-11-28`) as that day on this phone, not as midnight in UTC. */
function localDay(date: string): Date {
  const [year, month, day] = date.split('-').map(Number);
  return new Date(year, month - 1, day);
}
