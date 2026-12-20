# 51. Only Plus is offered, next to Free

[Decision 49](0049-plus-comes-in-three-tiers.md) divided HeroWeight Plus into three tiers. Nothing of it has been
sold. Three prices ask a player to work out which one is theirs before they know whether they want any.

**Decision.**

| | Free | Plus |
|---|---|---|
| A month | €0 | €4.99 (49 SEK) |
| A year | €0 | €39.99 (399 SEK) |
| Training and the game | all of it | all of it |
| History of every exercise, as charts | the last 90 days, by [decision 52](0052-training-analysis-counts-and-does-not-judge.md) | yes |
| Workouts built with AI | 3, ever | 15 every 30 days |
| Avatars and level card styles | standard and earned | the exclusive ones too |

- **Plus is the one thing on offer,** by the month or by the year: two products in the App Store, not six. The
  prices are still planned and not final.
- **Plus has 15 workouts built with AI every 30 days,** up from 10. The three free ones are counted apart, so
  somebody whose Plus ends has those they did not use.
- **`LITE`, `PLUS` and `MAX` stay in the backend,** with what each had: Lite the history and the avatars, Max 30
  workouts. An admin can still give any of them, and what was given is not changed. The app shows Lite
  or Max only to somebody who has it.
- **Nothing that is free moves.** [Decision 46](0046-plus-sells-tools-and-looks-never-the-game.md) holds as it is.

**Why.**

- **Why not take the tiers out.** Grants of them exist, and the [plan](../plus-roadmap.md) is to look at Lite and
  Max again once there are subscribers to ask. Offering one later is then a change of words.
- **Why 15.** It is a workout every other day, which is about what somebody trains who builds each one new.
  By the estimate of decision 49 (about $0.05 each) it costs $0.75 a month when every one is used.

**Consequence.**

- The cost is an estimate. It has to be measured with a real key, failed attempts included, before
  Plus is sold (step 14.3 of the [roadmap](../roadmap.md)). Measured on 2026-12-21 with twenty written
  requests: about $0.015 a workout and $0.027 at most, so $0.25 a month when every one is used. A request
  that is declined costs about $0.011.
- The number is a setting (`heroweight.coach.plus-drafts`), and is written out in the app and on the landing page.
  A test in the app (`membership/plus.test.ts`) fails when they differ, or when the page offers another tier.
- What a feature asks to know who has Plus is in [membership.md](../membership.md).
