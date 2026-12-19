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
| 1 | B1 | rough | A session without weights is listed as `0 kg` on Train, and `0` `Kg lifted` on its screen. Leaving it out would say more. Seen while the script was written | fixed |
| 2 | I4 | rough | An appeal against XP that was taken back does not say which session it is about. Two from one player can only be told apart by what the player wrote. Seen while the script was written | open |
| 3 | B1 | rough | The level card looks the same at level 1 and level 200 | fixed |
| 4 | B1 | rough | On Train, today's quests and the recent sessions have the same card, colour and icons, and cannot be told apart | fixed |
| 5 | B1 | rough | The orange of the main button does not look good. It is teal now, and so are the icon, the splash, the emails and the legal pages | fixed |
| 6 | E5 | wrong | Nothing says that there is something unread: an account standing that was not opened, new posts, new progress | fixed |
| 7 | A6 | rough | A player has no picture, and no avatar for who does not want one | fixed |
| 8 | G6 | wrong | Somebody who is left out of leaderboards could not tell that they can still read everybody's records | fixed |
| 9 | D2 | rough | Ranks that are not reached look like the ones that are | fixed |
| 10 | H1 | rough | The feed is dull, and a finished session is a wall of text | fixed |
| 11 | F2 | rough | A quest that waits to be claimed is easily missed | fixed |
| 12 | C3 | rough | Logging a set is a form that is filled in again for every set. Nothing shows what is left, what was done the last time, or how long it has been, and a mistake has to be removed and logged again. A set is a row with a tick now ([decision 41](decisions/0041-a-set-is-a-row-to-tick.md)) | fixed |
