# 40. A shared session is kept in numbers too

A post is sentences the backend wrote when it happened
([decision 28](0028-milestones-post-themselves-and-a-workout-is-shared.md)). For a session that made a wall of
text: `50 min, 24 sets, 10,560 kg lifted`, then a sentence for every exercise.

**Decision.**

- **A post about a session also keeps its figures** (`feed_post.workout`): the minutes, the sets, the
  kilograms and the first exercises with how many sets each. The app draws those.
- **The sentences stay.** An app from before this shows them, and so does anything that reads a post
  as text.
- **It is a copy from the moment of sharing,** like the sentences. The feed still asks no other
  module for anything when it is read.
- **Old posts have no figures.** The app reads them back out of the sentences, whose wording the
  backend fixed. A sentence it does not know is shown as it is.

**Why not** fetch the session when the feed is read: it belongs to `training`, and is the player's
own. What was shared is what the post says, not whatever the session is.
