# 49. Plus comes in three tiers

[Decision 46](0046-plus-sells-tools-and-looks-never-the-game.md) says what may be sold. This says how it is
divided. The landing page shows it; the app and the backend do not have it yet.

**Decision.**

| | Plus Lite | Plus | Plus Max |
|---|---|---|---|
| A month | €1.99 | €4.99 | €7.99 |
| A year | €15.99 | €39.99 | €63.99 |
| History of every exercise | yes | yes | yes |
| Supporter avatars | yes | yes | yes |
| Level card styles | | yes | yes |
| Workouts built with AI, every 30 days | the 3 free tries | 10 | 30 |

- **Each tier has everything of the one before it.** A year costs about eight months.
- **The prices are planned, not final.** They are set in App Store Connect, and the app will read
  them from there. The landing page says that nothing is on sale yet.
- **The tiers are not called after ranks, and do not look like them.** "Plus Gold" next to the rank
  Gold would say that a rank can be bought.
- **Plus Max is what Plus is in the code today:** all of it, with 30 workouts. Plus given by an admin
  stays that.

**Why.**

- **Why the AI is what separates them.** It is the one thing that costs money each time it is used:
  about $0.05 a workout by estimate, so $0.50 a month for Plus and $1.50 for Max when every one is used.
  The history and the looks cost nothing to give, so they are what the cheap tier is made of.
- **Why the history is in the cheapest.** It is the reason to pay that grows the longer somebody trains.

**Consequence.**

- `membership` has to know which tier somebody has, not only whether they are a member, and
  `coach` its limit for each. That is step 14.4 in the roadmap, before anything can be bought.
- In the App Store the six products (three tiers, by month and by year) are one subscription group, so
  that nobody can pay for two tiers at once and changing tier is Apple's to handle.
