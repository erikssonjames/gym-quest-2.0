# 26. A record is the best set that counts, and a leaderboard takes a video

The roadmap asked section 8 for automatic personal records, global records handed in with a video,
and leaderboards. It left two questions open: which categories a leaderboard has (bodyweight class,
sex, age), and what standard each exercise is held to.

**Decision.**

- **A personal record is worked out, not stored.** Records keep one row per finished workout
  (`record_workout`): the best set of each of its exercises by every measure, its *marks*. A
  player's record is the highest mark among their workouts that count, worked out when it is asked
  for. Nothing says "this is the record" anywhere in the database.
- **Four measures.** A lift has its heaviest set (`WEIGHT`) and an estimate of what its player could
  lift once (`ONE_REP_MAX`, Epley's formula, from sets of twelve reps or fewer). A bodyweight
  exercise has the most reps in one set (`REPS`) and the most weight added (`WEIGHT`). A hold has
  its longest (`SECONDS`).
- **A record needs something to beat.** The first time an exercise is done its sets are the
  player's best, and are listed as such, but the workout "set" no record. A workout's new records
  are its marks that were higher than everything before it.
- **Two modules tell records of a workout.** Training tells of the sets, integrity of whether the
  workout counts. Either can be heard first; the row is made by whichever is, and counts once both
  were.
- **A workout counts for records as it does for quests.** One whose XP is held counts when a
  reviewer lets it through. One received too late never does. One that is deleted, or whose XP a
  reviewer takes back, stops, and the record before it is the record again.
- **Records pay no XP,** neither a personal record nor a place on a leaderboard.
- **Twelve leaderboards, each with a written standard.** Back squat, bench press, deadlift and
  overhead press are ranked by the heaviest single lift. Pull-up, chin-up, push-up and dip by the
  most reps in one set. Plank, dead hang, L-sit and handstand hold by the longest hold. A board is
  a row of `record_board`: the exercise, the measure, and the standard as a few sentences. Like a
  quest it is added by migration and not edited once players are on it.
- **A set gets on a board with a video.** The player hands in a video of the best set of one of
  their workouts that count (`PUT /api/v1/leaderboards/{board}/submissions/{id}`). What is ranked
  is the set as it was logged. It waits in the review queue as a `RECORD_VIDEO` with the standard
  and the logged set in sentences; a reviewer accepts it or turns it down with a note. One video
  per board waits at a time, a video proves one thing, and only a set that beats the player's own
  place can be handed in. For a hold the video has to run at least as long as the hold.
- **A ranking is put together when it is read.** A player's place is the best of their accepted
  sets whose workout still counts. Of two that are level the earlier one ranks higher. Players a
  sanction leaves out of leaderboards, and banned ones, are not on it: records ask
  `moderation.LeaderboardExclusions` every time.
- **Two divisions: Open and Women.** Everybody is ranked on the open boards. A player who says so
  is ranked on the women's boards as well. It is the one thing a player tells records about
  themselves (`record_player`), it is optional, and it can be changed.
- **No bodyweight classes and no age groups.** Nothing about the player's body or age is collected.
- **The numbers** are `record_rules`: the longest set an estimate is made of (12 reps), and how
  many places of a board one answer lists (50).

**Why.**

*Worked out, for the reason quests count ([decision 24](0024-quests-count-workouts-and-are-claimed.md)).*
A stored "current record" has to be put right whenever a workout is deleted, revoked or
reinstated, in whatever order those are heard, and the right value is then the best of what is
left, which needs the other workouts anyway. Reading a player's workouts on every look at their
records is a few hundred small rows a year.

*Training's event, although nothing is paid for being finished.*
[Decision 19](0019-a-workout-is-assessed-before-it-is-paid.md) has integrity leave the weight out
of what it passes on, so that XP cannot follow the number on the bar. A record is that number.
Records therefore take the sets from `WorkoutFinished`, and still only count a workout on
integrity's word.

*No XP.* The weight is typed in. [Decision 16](0016-skills-levels-and-the-first-numbers.md) and
[decision 20](0020-what-a-day-pays-and-what-effort-is.md) keep XP from following it, and a reward
for a personal record would be exactly that. A place on a leaderboard is checked, but paying for
rank would pay the same few players again and again. A record is its own reward here; a quest
that counts records can come later, as a row quests can count.

*An estimate as well as the heaviest set,* because somebody who trains in sets of five or eight
would otherwise only see a record on the day they add a plate. One more rep at the same weight is
progress, and the estimate says so. Twelve reps is where the formula stops being worth anything.

*A short list of boards.* A board is only fair if everybody on it did the same thing, and only
reviewable if the reviewer knows what that is. Twelve standards can be written and held to. More
boards are more rows.

*The set as logged, not a number typed next to the video.* The entry and the player's own history
then say the same thing, the catalog's bounds apply, and a workout a reviewer finds to be made up
takes its entry with it. The reviewer reads what was logged and checks the video against it.

*Open and Women, and no more.* Sex is the largest single difference in what people lift, it is one
optional field, and "open" asks nobody anything. Bodyweight classes would be fairer for the four
lifts, but a video cannot show what somebody weighs, so a class would be the player's word, with
every reason to say a lighter one; and bodyweight is health-adjacent data, which section 12 has to
decide about first. Age needs a birth date, and section 12 has not settled a minimum age either.
The eight boards for reps and holds are fair without classes.

*The division lives in records, not on the profile.* Only leaderboards use it, and it is nobody
else's business. Identity stays what the other modules build on.

*Left out by asking moderation, not by listening.* A sanction and its lifting are events that can
arrive in either order. A question asked when the board is read has no order to get wrong, and
the sanction takes effect at once.

**Consequence.**

- A record appears a moment after the workout is stored, like its XP. The app asks again shortly
  after, as it does for the levels.
- Workouts from before this section count for nothing in records. Nothing goes back over them, as
  in sections 4, 5 and 7.
- A hold can only be handed in if it fits in a video, which is three minutes
  (`heroweight.media.max-video-duration`). That bounds the plank board, where many players hold
  longer: the first to hand in three minutes leads it. Raising the limit is a setting, and costs
  reviewers' time.
- A board is read whole and ranked in memory. That is fine for thousands of entries. A ranking
  kept per board is the step after that.
- The division is the player's word. A reviewer reads it with every video the player hands in,
  and has the leaderboard exclusion for somebody who abuses it.
- An accepted video stays accepted. A reviewer who finds out later takes back the XP of the
  workout, which takes the entry off the board, or leaves the player out of leaderboards.
- The video of an accepted set is kept after its workout is deleted. Media keeps what a reviewer
  accepted; nothing tells it that the set is gone.
- Nobody but its owner and reviewers can watch a record's video. Showing it to other players is a
  question of privacy for section 9.
- Nothing announces a record. Section 9's feed can: `PersonalRecords.brokenBy` says what a workout
  set, and an event for it is one line where a workout is taken in.
- `ReviewKind` has a fourth value, moderation its first public query, and media a second one
  (`VideoEvidence.lengthOf`).
