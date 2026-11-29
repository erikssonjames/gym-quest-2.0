# 22. Three sanctions above the hold, each with a reason and one appeal

[Decision 7](0007-trust-model.md) ends in a ladder: flag, XP hold, ledger reversal, leaderboard
exclusion, ban, with appeal. Section 5 built the first two steps. These are the other three.

**Decision.**

- **A sanction is a row that is never deleted.** Who it is about, which kind, the reason in words
  the player reads, who imposed it and when. Lifting it fills in who and when. The player's appeal
  and the answer to it are written into the same row.
- **The reviewer's phone names it** (UUIDv7): `PUT /api/v1/admin/sanctions/{id}`. Sending it twice
  imposes one. A player is excluded once at a time and banned once at a time, and the XP of a
  workout is taken back once ever (`already_sanctioned`). Nobody sanctions themselves.
- **`XP_REVERSAL` takes back what one workout paid.** Moderation only records it and says so.
  Integrity decides whether there is anything to act on: the workout has to be this player's, paid,
  and still there. It then marks the assessment `REVOKED`, so the workout stops counting towards
  the player's baseline and costs trust like a refused hold, and publishes `WorkoutRevoked`.
  Progression writes the reversal rows.

  ```
  SanctionImposed → integrity revokes → WorkoutRevoked    → progression reverses
  SanctionLifted  → integrity restores → WorkoutReinstated → progression gives back
  ```

- **XP that comes back is a source of its own.** A lifted reversal does not touch the workout's
  rows. It adds awards under `RESTORATION`, with the workout's id and the amounts the reversals
  took. If the player later deletes the workout, integrity publishes `ReinstatementWithdrawn` and
  those are reversed too.
- **`LEADERBOARD_EXCLUSION` is a state and nothing more yet.** There are no leaderboards before
  section 8, which will read it. The player is told and can appeal all the same.
- **`BAN` is enforced where requests are let in.** Moderation calls `identity.AccountAccess.ban`.
  The account's next access token carries `banned`, and with such a token only `/api/v1/me/**` and
  `/api/v1/sanctions/**` answer; everything else is refused with `account_banned`. A banned
  account can still sign in. The app shows it one screen: that it is banned, why, the appeal, and
  `Sign out`.
- **One appeal per sanction**, while it is in place: `PUT /api/v1/sanctions/{id}/appeal`, up to
  1,000 characters. It joins the review queue
  ([decision 21](0021-one-review-queue-that-other-modules-ask.md)). Granting it lifts the sanction;
  refusing it leaves the sanction and the reviewer's answer. A reviewer can also lift a sanction
  directly, and an appeal that was waiting then counts as granted.
- **The player is told in the app.** `GET /api/v1/sanctions` is their own list. Profile shows
  `Account standing` only to somebody who has an entry. A session whose XP was taken back says so
  under "How it was counted".

**Why.**

*Integrity is the gate for XP, again.* [Decision 19](0019-a-workout-is-assessed-before-it-is-paid.md)
made progression pay on integrity's word only. Taking XP back goes the same way round, for the
same reason: progression should not have to know what a sanction is, and moderation cannot know
whether a workout was ever paid.

*A source of its own for what comes back.* The ledger has one row of each kind per source and
skill, which is what makes paying safe to repeat, and a row is never changed. Giving XP back by
"un-reversing" would break one of the two. A second source keeps both, and the ledger still reads
as what happened: paid, taken back, given back.

*A banned account can sign in.* The appeal is in the app. An account that could not sign in could
not read why it was banned or say anything about it, and the answer would have to travel by email.
The price is that a ban is a claim in a token and takes up to fifteen minutes to bite, like a role
change.

*A call into identity, not an event.* Everything else between modules is an event. But identity is
what every module builds on, and it cannot listen to any of them without closing a circle.
`AccountAccess` is the one command another module calls, and it says so.

*One appeal.* More than one turns a decision into a conversation, and there is one reviewer.

**Consequence.**

- A sanction for a workout that was held, is gone, or belongs to somebody else is recorded and
  does nothing. Integrity logs it. The app only offers `Take back XP` on a paid workout of the
  player whose page it is, so this takes a direct call to the API.
- A workout that was revoked and reinstated no longer takes its place in the day's limit
  ([decision 20](0020-what-a-day-pays-and-what-effort-is.md)): the limit leaves out sources that
  were reversed. Workouts logged later on that same day could be paid slightly more than they
  should. It needs a lifted sanction and more training on the same UTC day to matter.
- A turned-down hold is still final and has no appeal. It is a decision about one workout's XP that
  was never paid, not a sanction.
- Erasing an account erases its sanctions and the reviews about it. Somebody who is banned can
  delete the account and sign up again with the same address. Stopping that means keeping
  something about a person who asked to be forgotten, and is a question for section 12.
- The app renews its token once when a request is refused with `account_banned`, so a lifted ban
  is over at the next request and not fifteen minutes later.
- Nothing emails the player about a sanction or an answered appeal. They find it in the app.
