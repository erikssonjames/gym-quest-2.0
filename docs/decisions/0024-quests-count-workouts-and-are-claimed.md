# 24. Quests are counted from assessed workouts, claimed by the player, and go when the workout goes

The roadmap asked section 7 for a quest engine (daily, weekly, milestone, streak, skill, quest
lines), rewards, and quests verified with a video. The design system had already drawn the player's
side: a quest card with a `Claim reward` button, badges with tiers that pay by themselves, today's
quests on Train. This is the backend that fits those, and what each of the roadmap's words became.

**Decision.**

- **Four kinds of quest, and badges.**

  | The roadmap said | It is | Counted over | Paid |
  |---|---|---|---|
  | daily | a `DAILY` quest | the player's day | when claimed |
  | weekly | a `WEEKLY` quest | the player's week, Monday to Sunday | when claimed |
  | quest lines | `JOURNEY` quests, each naming the one before it (`requires`) | everything the player ever did | when claimed |
  | skill, video-verified | `SKILL` quests | nothing: a reviewer accepts a video | when claimed |
  | milestone, streak | badges with tiers | everything the player ever did | by itself, when a tier is reached |

- **Definitions are rows.** A quest is a row of `quest`: a metric, an optional skill or exercise
  that its sets must be of, a target, and what it pays. A badge is a row of `badge` with its tiers
  in `badge_tier`. They are added by migration and never edited, because claims were paid on them:
  new numbers are a new quest under a new id, and the old one gets a `retired_at`. The numbers that
  belong to no single quest are `quest_rules`, one JSON document per version, like the progression
  rules.
- **Seven metrics, none of them kilograms:** `WORKOUTS`, `SETS`, `REPS`, `HOLD_SECONDS`,
  `TRAINING_DAYS`, `SKILLS_TRAINED`, `STREAK_WEEKS`.
- **A day and a week have one quest per slot.** Daily and weekly quests carry a `slot`: 1 is done
  by showing up, 3 takes a long session. Each period gets one quest per slot, the same for every
  player, drawn from the date the first time anybody asks and kept in `quest_rotation`. A slot never
  asks for the same thing two periods in a row.
- **Progress is not stored.** Quests keep one row per assessed workout (`quest_activity`): the
  player's day it belongs to and its sets added up per exercise. Where a quest stands is counted
  from those rows every time it is asked. Only what was paid is stored: `quest_claim` and
  `badge_award`.
- **A workout counts on integrity's word.** Quests listen to `WorkoutAssessed`, never to
  `WorkoutFinished`. A workout logged live or typed in afterwards counts. One received too late does
  not, and one whose XP is held starts counting when a reviewer lets it through.
- **A quest is claimed, a badge is not.** A finished quest is `CLAIMABLE` until the player claims
  it (`PUT /api/v1/quests/{id}/claim`), also for seven days after its day or week ended. A badge's
  tier is awarded and paid in the transaction that takes in the workout.
- **Progression pays.** Quests publish `RewardEarned` with an id for the payout; progression writes
  one `AWARD` row under the source `QUEST` or `BADGE`. A reward names a skill to be paid in, or
  none: then it only counts towards the overall level. Rewards are outside the day's limit
  ([decision 20](0020-what-a-day-pays-and-what-effort-is.md)).
- **What a workout earned goes when the workout goes.** When a workout is deleted, or a reviewer
  takes its XP back, the claims and tiers that no longer hold without it are withdrawn:
  `RewardWithdrawn`, and a `REVERSAL` row. The quest is open again. If the workout is reinstated,
  the quest can be claimed anew and the tier is awarded anew, each as a new payout with a new id.
- **A skill quest is proven with a video.** The player uploads one through `media`, looks at it,
  and hands it in under an id the phone chose (`PUT /api/v1/quests/{id}/submissions/{submissionId}`).
  Quests check with `media.VideoEvidence` that the video is the player's and passed its check, and
  ask for a review of kind `QUEST_VIDEO` with the quest's standard as a sentence. Accepted, the
  quest can be claimed. Turned down, the player reads the reviewer's note and can hand in another.
  One video per quest waits at a time, and a video proves one thing.
- **The first numbers.** A day's three quests pay 40, 80 and 120 XP, a week's three 150, 250 and
  400. The journey's eight steps pay 3,950 XP in all, the nine skill quests 12,500. Badge tiers pay
  from 100 XP for the first to 5,000 for a thousand workouts or a year's streak.

**Why.**

*Claimed, because the design system says so, and because it is the better game.* The earned moment
belongs to a press of a button: the player sees what they did and takes the reward. A badge is the
opposite, something that happens to you while you train, so it pays without asking.

*Counted, not incremented.* A counter that goes up on every workout has to come down again exactly
right when a workout is deleted, revoked or reinstated, in whatever order those arrive. Counting
from the workouts that count has no such state: an event is heard twice or out of order and the
count is still what the rows say. It costs a read of the player's workouts for every look at the
board, which is a few hundred small rows a year.

*Taken back with the workout.* [Decision 17](0017-a-finished-workout-can-be-deleted-not-edited.md)
takes a deleted workout's XP back, and [decision 22](0022-sanctions-and-the-one-appeal.md) lets a
reviewer take back the XP of a made-up one. If the quests it finished kept their rewards, the
sanction would leave the larger part of the gain in place, and quest XP has no daily limit to bound
it. The cost is that deleting an old workout can reopen a quest. That is honest, and the player
sees it.

*No kilograms.* [Decision 16](0016-skills-levels-and-the-first-numbers.md) and decision 20 keep XP
from following the number on the bar, because that number is typed in. Integrity does not even pass
the weight on. A quest to lift 5,000 kg in a week would pay for typing, so there is none, though
the gallery's made-up data had one. Strength itself is rewarded where it can be checked: the skill
quests here, and the records of section 8.

*Skill quests are feats with the body's own weight.* A pull-up or a handstand is the same feat for
everybody and shows on a video. A 100 kg bench press is a different feat at 60 kg bodyweight than
at 110, and section 8 has to settle classes before anything measured in kilograms is fair.

*Typed in afterwards still counts.* Paying half XP for it is a price. Not counting it for quests
would be a wall: somebody who always logs after the gym would never finish one.

*One quest per slot, the same for everyone.* Three quests of rising difficulty give every player
something within reach and something to stretch for. Drawing from the date needs no job and no
state per player, and two friends have the same quests to talk about.

*About a fifth more XP.* Worked out by hand against the players of decision 20: the casual player
(two sessions a week) earns about 350 XP a week in quests on top of 2,350, the consistent one about
1,000 on top of 5,900, the obsessive one about 2,100 on top of 17,850. Quests reward turning up and
variety more than volume, so they help the casual player most in proportion.

**Consequence.**

- XP of a claim arrives a moment after the claim, like a workout's. The app shows the quest as
  claimed at once and asks for the levels again shortly after.
- A reward that names no skill raises the overall level and no skill. The total XP is no longer
  the sum of the skills' XP.
- Workouts from before this section count for nothing in quests and badges. Nothing goes back over
  them, as in sections 4 and 5.
- A decision about a workout that quests have not heard of yet fails and is handed in again
  ([decision 18](0018-failed-listeners-are-retried.md)). For a workout from before this section it
  fails for a day and is then given up, which does no harm.
- Withdrawing looks at every standing claim of the player, and the board reads all their workouts.
  Both are fine for years of one player's data. A table of running totals per player is the
  step after that, if it is ever needed.
- A claimed journey step that is withdrawn does not take the later steps with it. They stay
  claimed, and the earlier step is open again.
- An accepted video stays accepted. There is no way yet to take back a skill quest; a reviewer who
  finds out later has the sanctions.
- The balancing simulator does not play quests. The numbers above are estimates, and the first
  thing to look at when real players have used them.
- A new kind of quest is a row. A new metric is an enum value and a line in `Tally`.
- `ReviewKind` has a third value, and `media` its first public query. Section 8 uses both in the
  same way.
