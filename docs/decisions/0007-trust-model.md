# 7. Self-reported data is trusted in layers

Workouts are typed in by the user, so the system cannot know they happened. No single check fixes
that. The design stacks cheap layers and makes cheating unrewarding.

**Decision.**

1. **Hard bounds per exercise.** Values outside human possibility are rejected at input.
2. **Plausibility rules relative to the user.** Jumps against their own history, ratios against
   bodyweight, volume spikes, sets per minute, backdating. A rule produces a flag with a severity;
   severe flags hold the XP until someone reviews it.
3. **Live logging earns full XP.** A workout logged set by set in a real session counts fully. One
   typed in afterwards earns less, within a short backdating window.
4. **A bounded XP economy.** Diminishing returns within a session and a day, then an absolute daily
   cap set where an honest elite day barely reaches it. XP follows effort relative to the user's own
   baseline, not raw numbers.
5. **Verification tiers.** Unverified data affects only the user's own progression. Global PRs,
   verified leaderboards, skill quests and top badges require an approved video.
6. **Social accountability.** Friends see what is posted, and anyone can report.
7. **A sanction ladder.** Flag, XP hold, ledger reversal, leaderboard exclusion, ban — with appeal.

Review is done by an admin at launch. The review model stores reviewer and decision per submission so
trusted users can be added as reviewers later.

**Later, optional.** Apple Health and Health Connect sessions, gym check-in, and in-app recording with
a challenge code against reused videos. These raise a trust score; they never gate basic use.
