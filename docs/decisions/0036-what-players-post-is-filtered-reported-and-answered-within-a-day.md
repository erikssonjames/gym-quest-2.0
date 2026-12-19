# 36. What players post is filtered, reported, and answered within a day

Apple and Google ask the same of an app whose users see each other's content: terms that forbid
objectionable content, a way to keep it from being posted, a way to report it and to block who
posted it, and somebody who acts on a report within 24 hours. Section 9 built reports and blocks.
This is the rest, and where it stops.

**What a player can put in front of another.** A username and a display name, a comment, and a
video on a leaderboard. A post is not written by the player: the backend says in its own words
what happened. A video is seen by a reviewer before anybody else sees it.

**Decision.**

- **The terms say it.** Section 4 of the terms lists what may not be posted and says there is no
  tolerance for it; everybody agrees to them (`docs/decisions/0034`).
- **A list of words nobody may post** (`platform.Wording`, `wording/refused.txt`). A comment, a
  username and a display name are checked before they are stored and refused with
  `wording_refused`. Whole words only, read through capitals, accents and digits standing in for
  letters. The list holds slurs and the few words that are only ever an attack, and nothing with
  an everyday meaning.
- **A report is answered within 24 hours.** The terms and the support page promise it. A report
  is the one kind of review with a time on it, so the service counts them apart:
  `heroweight_reports_oldest_open_timestamp_seconds`, and a line on the Operations screen whenever
  one waits.
- **Upholding a report removes the content** (section 9), and the reviewer bans the account from
  the player's page when the terms call for it. Nothing does that by itself.
- **The contact address is in the app** (Profile, Your data) and on the support page.

**Why.**

- **Why a word list, when it is so easy to get around.** It is not there to catch somebody
  determined. It is there so that the worst words cannot be typed in passing, and because the
  stores ask for a filter and reject apps that have none. Everything it lets through is what the
  report and the reviewer are for.
- **Why whole words.** Matching inside words refuses "Scunthorpe" and "grape", and a filter that
  refuses innocent names teaches players to work around it.
- **Why the list is short.** A word that is merely rude depends on who says it to whom. That is
  a reviewer's call, not a list's.
- **Why no filter on posts.** There is nothing in them a player typed.

**Consequence.**

- **The 24 hours rest on one person,** and on an alert that does not exist yet: the metric is
  there, the rule belongs in `k3s-config` (`apps/heroweight/monitoring.yaml`), next to
  `HeroWeightReviewsWaiting`, which only fires after three days. Until that rule is added, the
  promise is kept by looking.
- A name chosen before the list existed, or before a word was added to it, stays until somebody
  reports it.
- The list is English. Other languages are for reports.
- A video is never checked by a machine. Every one that anybody else can watch was accepted by a
  reviewer first.
