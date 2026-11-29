# 27. Following is one-way, and an account can be private

The roadmap asked section 9 for follow, privacy, and report and block, and left open how players
connect: asymmetric follow with optional private accounts, or mutual friends only. Section 8 had
left one more question to it: who may watch the video of a set on a leaderboard.

**Decision.**

- **Following is one-way.** A player follows another without the other following back. A row of
  `social_follow` is one direction, and says nothing about the other.
- **An account is public unless its owner says otherwise.** A public account is followed at once.
  A private account is asked: the follow waits as a request until its owner accepts it, and its
  posts and its lists of followers are only for the followers it let in. Whoever followed before
  the account became private keeps following, and an account that becomes public lets in everybody
  who was waiting.
- **Privacy lives in `social`,** as `social_player`, the way the division lives in records.
  Identity is not told.
- **Everybody's name, level and rank can be seen,** whether the account is private or not. A
  leaderboard shows the name anyway, and the level is what the game is about.
- **A block cuts both ways.** Whoever is blocked no longer finds the other: not the page, not the
  posts, not the comments, and a follow is refused as if there were no such player. The follows
  between the two end and do not come back when the block does. Only the one who blocked sees
  that there is a block, and can end it.
- **A banned player is shown to nobody.** Social asks `identity.UserDirectory.bannedAmong` when it
  lists players or posts, as records ask moderation who is left out of leaderboards.
- **Who may read whom is asked every time something is read** (`social.graph.Graph`). Nothing is
  copied to a follower, so there is nothing to take back when a follow ends.
- **A report goes into the one review queue** ([decision 21](0021-one-review-queue-that-other-modules-ask.md)),
  as a fifth `ReviewKind`, `REPORT`. A post or a comment is decided about once, whoever reports it
  and however often; upholding the report removes it. A report of a player is a review of its
  own every time, and upholding it does nothing by itself: the reviewer has the sanctions
  ([decision 22](0022-sanctions-and-the-one-appeal.md)). The reporter is not told how it went.
- **The video of a set that stands on a leaderboard can be watched by everybody who reads the
  board.** The hand-in says so before the video is sent. A video that waits, or was turned down,
  or whose set no longer stands, is still only its owner's and the reviewers'. Videos for skill
  quests stay private.
- **Records decide who watches, media hands out the address.** `media.VideoEvidence.ofAccepted`
  gives the playback address of an accepted video to the module that asks, and
  `GET /api/v1/leaderboards/{board}/submissions/{id}/video` is records answering for it.

**Why.**

*One-way, because of the leaderboards.* The game ranks strangers against each other. Somebody who
sees a name above their own wants to follow it, and should not have to be accepted as a friend by
a person they have never met. Mutual friends would also make the feed as small as a player's
circle of friends who happen to use the app, which at the start is nobody.

*Private as a choice, not as the default.* A training log says where somebody is and when, and
some people will not want that seen by anybody who looks. They get a switch. Everybody else gets
a feed with something in it from the first day, which a game that is all requests would not have.

*In `social`, not on the account.* Only social asks whether an account is private, and it has to
ask on every read. Identity stays what the other modules build on
([decision 26](0026-a-record-is-counted-and-a-leaderboard-takes-a-video.md) kept the division out
of it for the same reason).

*Asked when it is read.* A follow, a block and a privacy switch are all things a player expects to
work at once, and in both directions. A feed that is put together from who may read whom at the
moment of reading has no copies to chase after. The roadmap had already settled on reading the
feed this way.

*A block that the blocked player cannot see.* Telling somebody that they were blocked invites
exactly the attention the block is meant to end. To them the other player is gone, as a deleted
account would be.

*One review for a post, one per report for a player.* A post and a comment do not change, so a
second look at the same one decides nothing new, and five reports of it are one question. A
player can do something else tomorrow, so yesterday's dismissed report must not close the door.

*Upholding a report of a player does nothing by itself.* What should follow is a judgment about
the player, not about the report, and the reviewer already has three sanctions with an appeal
each. A fourth way to punish, without an appeal, would undo decision 22.

*The leaderboard video is public,* because a place on a board is a claim about everybody else on
it. A reviewer has seen it; the players it was ranked above have not. A place that can be checked
by the people it displaced is worth more than one they have to believe, and the reviewer's own
work is checked with it. This is the one video a player hands in to be compared, which is why it
is this one and not the skill-quest videos.

**Consequence.**

- There is no "friends" anywhere. A leaderboard of the people one follows would be the same
  ranking over a list of players; it is not built.
- A private account's name, level and rank are visible, and its place on a leaderboard with the
  video is too. Privacy covers the feed and the lists of followers, not the leaderboards. A
  player who wants neither does not hand in videos.
- Reading a feed asks identity who is banned and reads the reader's blocks, every time. That is a
  few small queries, fine at this scale.
- Blocking does not remove what the two said to each other's posts before. It is hidden from
  each of them and stays visible to everybody else.
- A reviewer who upholds a report of a player has to go and sanction them. Nothing reminds them.
- A reported post that its owner takes off the feed leaves the queue undecided
  (`ReviewWithdrawn`).
- Every video accepted before this decision became public with it. Production holds only test
  data, so nobody was promised otherwise.
- `ReviewKind` has a fifth value. Identity has three more public queries (`findByUsername`,
  `bannedAmong`, and `SignedInDevices` for decision 29), progression its first (`PlayerLevels`),
  training its first (`FinishedWorkouts`), and media a third (`VideoEvidence.ofAccepted`).
