# 35. Body weight is the player's to tell

The roadmap asked section 12 whether bodyweight is collected. Sections 5 and 8 had left two
things waiting on the answer: plausibility rules that compare a lift with the lifter, and
bodyweight classes on leaderboards.

**Decision.**

- **It is collected, and only from a player who chooses to tell it.** One number in kilograms,
  30 to 300, with one decimal, on the account (`app_user.bodyweight_kg`).
- **It rests on consent.** The first time it is saved the request has to say that the player
  agrees to it being kept (`consent`, else `consent_required`), and the moment is kept with the
  number. A new number needs no second agreement.
- **Taking it back erases it at once** (`DELETE /api/v1/me/bodyweight`): the number and the
  agreement both. A database constraint keeps one from existing without the other.
- **Nobody else is shown the number.** Other modules ask `identity.UserDirectory.bodyweightOf`,
  to show a player their own figures or, later, to place them in a class. A class is the most
  another player may ever learn from it.
- **It has one use today:** a player's own list of personal records says how many times their
  weight a lift is (`timesBodyweight`, worked out when the list is read, like the record itself).
- **Only the current weight is kept,** not how it changed.

**Why.**

- **Why collect it at all.** It is what makes two lifts comparable. Without it the boards stay
  open-weight for good, and a new player's first weights can only be checked against what any
  human can lift.
- **Why consent, when weight alone is arguably not health data.** It is data about the body, and
  next to a training log it says more than the number alone. Treating it as the law treats health
  data costs a tick and a delete button, and nothing has to be argued later.
- **Why a use now.** Data is collected for a purpose that exists. "For classes we may build"
  would be collecting on speculation, so the first use ships with the field, small as it is.
- **Why on the account, in `identity`.** Integrity and records both want it, and integrity comes
  before records in the chain: whichever of them owned it, the other would have to depend the
  wrong way. Identity is below both.

**Consequence.**

- A lift's multiple is of the weight the player has today, also for a lift from two years ago.
  The app says "body weight" and not "body weight then"; a history of weights would fix it and
  would be more data.
- Bodyweight classes and ratio rules are still to build. A class needs enough players in it to
  mean anything, which is a question for after the beta. A ratio rule can only ever be one more
  signal: a player who has not told their weight must not be worse off for it.
- The weight goes with the account when it is erased, and is in the export.
- It is never logged: the service logs that consent was given or withdrawn, not the number.
