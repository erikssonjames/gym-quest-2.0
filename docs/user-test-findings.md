# What the user test found

One row for each thing that differed from [the script](user-test.md), or was ugly, confusing or
missing. Writing it down is all the test does; fixing is separate work, and a fixed row stays with
the commit that fixed it.

**How bad:** `blocks` (the flow cannot be finished, or data is wrong), `wrong` (something is not what
the script says), `rough` (it works and is unclear or ugly).

**State:** `open`, `fixed`, `as intended`.

## Sittings

| Date | Where (browser or phone, theme) | Flows walked |
|---|---|---|
| | | |

## Findings

| # | Flow | How bad | What was seen, and what was expected | State |
|---|---|---|---|---|
| 1 | B1 | rough | A session without weights is listed as `0 kg` on Train, and `0` `Kg lifted` on its screen. Leaving it out would say more. Seen while the script was written | open |
| 2 | I4 | rough | An appeal against XP that was taken back does not say which session it is about. Two from one player can only be told apart by what the player wrote. Seen while the script was written | open |
