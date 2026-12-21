# 54. A profile shows the game to everybody, and is the same for the player themself

A player's page showed a name, a level and the posts, and nothing of what the game is about: no skills,
no badges, no records. James asked for a proper profile, the same for somebody else's and for the
player's own, with the level card on it and a tab for the posts. [Decision 27](0027-following-is-one-way-and-an-account-can-be-private.md)
had made the name, the level and the rank everybody's, and left the rest of the game unsaid.

**Decision.**

- **The game side of a profile is everybody's,** also of a private account: the level card (level, XP, rank),
  the skills, the week streak, every badge with its tier and progress, and the exercises with the three latest
  personal records. A private account still keeps its posts and its lists of followers to the followers it let
  in. Only a block or a ban hides a profile, as it hides the page.
- **Never on it:** held XP, what a badge's tier paid or the next one pays, a record set against the
  player's body weight ([decision 35](0035-body-weight-is-the-players-to-tell.md)), and the workouts a record is
  from.
- **Each module says what of its own is shown,** through a public service in its base package:
  `progression.PlayerLevels.standingOf`, `quests.PlayerBadges`, `records.PlayerRecords`. `social` already
  depends on all three, so `social.profile.Profiles` puts them together and asks `Graph` who may see whom,
  and `GET /api/v1/players/{id}/progress` is social answering. Nothing of it is stored; a level is still worked
  out when it is read ([decision 16](0016-skills-levels-and-the-first-numbers.md)).
- **The Profile tab is the player's own profile,** the same screen others see (`social/player-profile.tsx`),
  with `Customize profile` in place of `Follow` and the ways to the whole of the records and the ranks.
  Everything that was on the tab before (privacy, account, data, Plus, standing, admin, about) is on
  `Settings`, behind a gear in its header.
- **There is no Progress tab any more; the app has four.** What was only the player's is at the top of the
  `Progress` part of their own profile: held XP, and `Your training` with the ways to the personal records,
  weekly reports, training analysis and leaderboards. The leaderboards also have a button in the Feed header,
  since they are about everybody. Somebody else's profile has none of it.
- **What went up is news on Profile.** The dot for a level, a skill, a badge's tier or a record moved from the
  Progress tab to the Profile tab, and the moment of a badge's tier plays at the top of the player's own
  profile, where the badge is shown. Neither is on somebody else's profile.

**Why.**

*Everybody's, because the level already is.* The game ranks strangers against each other, and a badge or a
skill says no more about a person than the level they add up to. A training log says where somebody is and
when; a badge does not. Records are the closest to the log, so only the best sets of the last few exercises
are shown, without the session or the day's other sets, and never next to a body weight.

*The same screen for the player's own.* One screen to learn, and the player sees exactly what others see. It
costs a gear: the settings that lived on the tab move one tap further away, and some of the profile repeats
Progress. Held XP and the other things that are only the player's would otherwise make the "same" screen two.
*No Progress tab.* Once the profile showed the level, skills and badges, Progress was held XP and four links.
Each thing now has one place to be found, the news of it is marked where it is, and the bar has room for four
tabs. The cost is one more step to the records and reports, which are below the level card and the follow
card of the profile, and a profile of one's own that is longer than anybody else's.

*Composed in social.* The modules that own the numbers cannot ask social who may see them without depending
on it, and social depends on them already. A public service per module keeps what is handed out next to what
it is made from, and a test in `SocialApiTests` fails if held XP, a tier's pay or a body-weight multiple shows
up in the answer.
