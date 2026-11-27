# 5. XP is a ledger, and game rules are data

**Decision.** Every XP change is a row in an append-only `xp_event` table (source, amount, rule
version, status). A user's total and level are cached projections of that table. The numbers that
define the game — XP rules, daily caps, plausibility thresholds, the exercise catalog, quest
definitions — are versioned data in the database, not constants in code.

**Why.** XP will be held, reversed and audited once cheating is handled, and those are easy as new
rows and painful as edits to a running total. Balancing a game takes many small adjustments, and
they should not each need an app release.

**Consequence.** A health-check job compares ledger sums with cached totals. The level curve is
computed on the backend and served to the app, so the formula exists in one place.
