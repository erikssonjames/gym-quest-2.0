# 28. Milestones post themselves, and a workout is shared

The roadmap asked section 9 for a feed with reactions and comments, and left open which events
post automatically and which ask first. It had already said how the feed is read: put together
when it is asked for, from the posts of the people a player follows.

**Decision.**

- **Milestones post themselves.** A rank reached, or a level that crosses a multiple of five; a
  reward that is earned once (a badge's tier, a step of the journey, a skill quest); the personal
  records a workout set; a set that a reviewer accepted onto a leaderboard.
- **A workout is only posted when its player shares it,** from the session's screen. Nothing
  posts a session by itself.
- **A quest of a day or a week is not posted.** It comes round again.
- **Any post can be taken off the feed by its owner,** also one that posted itself. A shared
  session can be shared again afterwards.
- **A post is a row written once.** `feed_post` holds who, what kind, what it is about, and what
  it says: a headline and a few lines, in sentences written when the post is made. There is one
  post per kind and subject, so an event heard twice posts once.
- **Each post follows an event of the module that owns the thing.** `progression.LevelReached`
  (which now says where the player came from and the rank they are in), `quests.RewardEarned`
  (which now says whether the reward is earned once), and two new events of records:
  `RecordsBroken`, published when a workout that set records starts counting, and
  `LeaderboardEntered`, published when a video is accepted. A shared session is the one post
  social asks for itself, from `training.FinishedWorkouts`.
- **What stops holding is written down, not undone.** A workout that is deleted, or whose XP a
  reviewer turned down or took back, and a reward that was withdrawn, become rows of
  `feed_withheld`. A post that rests on one of them is left out when the feed is read. A workout
  whose sanction is lifted loses its row, and its posts are back.
- **The feed is read by id.** The backend names a post (UUIDv7), so the newest post has the
  highest id. A feed is the posts of a set of authors below an id, twenty at a time.
- **Three reactions, one per player and post:** `RESPECT`, `FIRE`, `STRONG`. A player can change
  theirs or take it back.
- **A comment is named by the phone** (UUIDv7), is five hundred characters at most, and is never
  edited. Whoever wrote it can remove it, and so can the owner of the post.
- **Whoever can read a post can react to it and comment on it,** and nobody else.
- **The numbers** are settings (`heroweight.social`): the size of a page, which levels are round,
  how many comments an hour and reports a day one player can make.

**Why.**

*Milestones without asking, because they are what the game hands out.* A level, a badge and a
record are the game saying "well done", and a game that asks before every one of them puts a
dialog between the player and the moment. They are also much rarer than sessions, so a feed
made of them stays readable.

*A workout only when shared, because it is a diary and not an award.* A session says when
somebody trained, for how long, and what they lifted. Most sessions are not news, and some a
player would rather not show. Posting every one would also drown the milestones: the feed of
somebody who follows ten people would be thirty sessions a week.

*Not every level.* The curve is steep at the start
([decision 16](0016-skills-levels-and-the-first-numbers.md)): a new player gains several levels
in a first week. A post for each would be the same sentence five times. A rank, and every fifth
level, is a pace that stays readable from level 5 to level 95.

*Sentences written when the post is made,* as the review queue does
([decision 21](0021-one-review-queue-that-other-modules-ask.md)). Social does not know what a
badge or a personal record is, and should not have to ask four modules to draw one screen. The
module that owns the thing says it in its event; the feed keeps what was said.

*Withheld at reading, for the reason records are counted at reading*
([decision 26](0026-a-record-is-counted-and-a-leaderboard-takes-a-video.md)). The end of a thing
can be heard before the thing: a workout deleted seconds after it was finished, a reward
withdrawn before it was announced. A post that is removed when its workout goes has to exist to
be removed. A list of what no longer holds, consulted when the feed is read, has no order to get
wrong, and a sanction that is lifted needs one row gone.

*Read-time fan-out,* as the roadmap had it. Writing a copy of every post into every follower's
feed pays off with millions of readers. Until then it is a second place for every privacy rule
of [decision 27](0027-following-is-one-way-and-an-account-can-be-private.md) to be wrong in.

*Three reactions and no more.* One would be a like button. Three is enough to say something and
few enough to count at a glance.

*No editing.* A comment that can be edited can be changed after it was answered or reported. A
reviewer decides about what was written, once.

**Consequence.**

- A milestone is on the feed a moment after it happened, like XP. The app asks for the feed again
  with the levels.
- A level post stays when the XP behind it goes: a deleted workout takes back its XP, not the
  post that said "reached level 10". Its owner can take it off.
- A player cannot switch the automatic posts off, only remove them one by one, or make the
  account private. A switch per kind is one column and one check where a post is made. Since
  step 12.1 there is one switch for all of them (`social_player.posts_milestones`), checked
  where a post is made; what is reached while it is off is not posted afterwards.
- A session can be shared while its XP is still held. It leaves the feed if a reviewer turns the
  XP down.
- A sanction that is lifted before the feed has heard of it leaves the workout withheld. The two
  are a reviewer's decision apart, so this has not been seen to happen.
- A post about a workout shows the exercises and totals as they were said then. Nobody but the
  owner can open the session itself.
- The comments of a post are its latest two hundred. There is no paging through older ones.
- Removing a post hides its reactions and comments with it; sharing the session again brings
  them back.
- Nothing ranks the feed. It is by time, and a busy account fills it.
