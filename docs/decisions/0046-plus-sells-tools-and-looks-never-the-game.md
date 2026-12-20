# 46. Plus sells tools and looks, never the game

HeroWeight gets a subscription, HeroWeight Plus. This says what may be in it, and how the service knows
who has it. How it is paid for is a decision of its own, made when the buying is built.

**Decision.**

- **Only new tools and looks are sold.** The first version has workouts built with AI, the history
  of each exercise as charts, and supporter avatars and level card styles.
- **Never for sale:** XP, levels, ranks, quests, badges, saving a streak, a place on a leaderboard,
  a faster review, a milder integrity check, and the copy of one's own data.
- **What is free today stays free.** Nothing moves from free to Plus.
- **Plus is offered where somebody reaches for something in it, and on Profile.** It never pops up, and
  never during a session or a moment of the game.
- **The backend decides who is a member,** in a module of its own (`membership`). Another module
  asks `membership.Memberships` when the thing is asked for: `require` answers anybody else with
  `membership_required` (402). The app shows what the backend says and unlocks nothing by itself.
- **Being a member is worked out from dates** each time it is asked, and never stored. Nothing is
  published when it ends.
- **An admin can give Plus until a date.** It costs nobody anything, and is for testers, the user
  test, and making up for something.
- **Plus is out of sight until it is on offer** (`MEMBERSHIP_ENABLED`, off). Somebody who was given it
  has it and sees it either way, so that it can be tried in production before anybody is told.

**Why.**

- **Why not XP or ranks.** The store listing promises leaderboards people can trust, and the terms
  that XP and ranks cannot be bought. One exception and neither is true.
- **Why nothing that is free today.** Players would lose something they have. A subscription that
  starts by taking away is the kind people warn each other about.
- **Why no stored yes or no.** Plus ends by a date passing, and no request arrives at that moment. A
  stored answer would need a job to correct it, and would be wrong until the job ran.
- **Why the app does not decide.** An answer on the phone can be changed on the phone. The things that
  cost money per use, above all the AI, are paid for by whoever runs the service.

**Consequence.**

- Until something in Plus is built, the screen lists it as coming. A feature is switched to ready in
  `mobile/src/membership/plus.ts` by the change that builds it.
- The row of an ended membership stays, so the app can say when it ended. It goes with the account,
  and is in the export without the admin who gave it.
- The texts that say HeroWeight is free and without purchases (the terms, the store listing, the
  landing page) are still true, and have to change before `MEMBERSHIP_ENABLED` is switched on.
