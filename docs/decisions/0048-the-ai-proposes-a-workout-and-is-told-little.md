# 48. The AI proposes a workout, and is told little

A player can have a workout built by Claude, Anthropic's AI. This says what the AI may do, what it is told,
and how it is kept from costing more than it should.

**Decision.**

- **The AI proposes, the player saves.** What comes back is a name, exercises with sets and reps or
  seconds, and a sentence on why. It is shown, marked as made by AI, and opens in the plan editor.
  Nothing is saved before the player does it. It never suggests a weight.
- **Nothing it says is taken on trust.** An exercise that is not in the catalog is left out, every number
  is brought within what the editor allows, and a name with a refused word in it is replaced.
- **One request, no agent.** The catalog is part of the request and the answer has a fixed shape.
- **It is told what it needs and nothing about who asks:** the goal, the minutes, the equipment, the
  player's own words, and which exercises were done in the last four weeks with how many sets. Never a
  name, an id, a weight that was lifted or the body weight. `coach.ai.Brief` is all of it, and
  `training.RecentTraining` has no weights in it to pass on.
- **Nothing is sent before the player agrees.** The agreement is a row of its own (`coach_consent`),
  asked for on the first use and taken back under `Your data`. Taking it back removes what was asked and
  proposed.
- **The text is kept for 30 days,** the row for as long as the account, because the tries are counted
  from the rows.
- **The answer is asked for, not waited for.** The request answers at once, the backend asks Claude after
  its transaction, and the app asks for the draft until it is done. The id comes from the phone.
- **Three tries in total for everybody, and more with Plus** (ten or thirty in thirty days, by
  [tier](0049-plus-comes-in-three-tiers.md)). A draft that failed costs no try.
  One account can ask fifteen times a day, failures included, and everybody together 200 times.
- **No advice on injuries, illness or diet.** The AI is told to answer such a request with no workout,
  and the app then says to ask in another way.
- **The model is a setting** (`COACH_MODEL`), Claude Opus 5.5 at low effort to begin with.

**Why.**

- **Why so little is sent.** Training says something about a body. Less of it outside our server is
  better, and the AI builds no better workout from knowing who asks. Plans hold no weights, so it needs
  none.
- **Why ask first.** The GDPR, and Apple's guideline 5.1.2(i), which wants explicit permission before
  personal data goes to a third-party AI.
- **Why not wait for the answer.** It takes up to a minute or so. A phone that loses its connection in
  that time would lose the answer and a try, and a database connection held that long is one of ten.
- **Why free tries at all.** Nobody can judge this from a description. Three are enough to see whether it
  is any good, and cost about fifteen cents.
- **Why a ceiling for everybody.** A try costs real money each time, unlike everything else here. A fault
  or a flood of made-up accounts should cost ten dollars, not a thousand. The spend limit at
  Anthropic is the second lock.

**Consequence.**

- Without `ANTHROPIC_API_KEY` the app offers nothing of this. Somebody who is not shown Plus is not
  offered it either, so it stays out of sight in production until Plus is on offer.
- On a developer's machine a stand-in builds the workouts (`coach.ai.StandInCoach`), so the screens can be
  walked through without a key. It says that it is one. What the real AI answers is only seen with a key.
- A draft that was being built when the service stopped is lost. The job `coach-clean-up` gives it up
  after five minutes, and the try comes back.
- Another model is a setting away, and should first be compared on the same twenty requests or so.
