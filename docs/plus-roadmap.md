# HeroWeight Plus — monetization and premium experience

**Proposal for [section 14](roadmap.md#section-14-where-it-stands).** The prices, allowances,
art counts and release order below are targets for testing. [Decision 51](decisions/0051-only-plus-is-offered.md)
settles the offer of phase 1, and [decision 49](decisions/0049-plus-comes-in-three-tiers.md) the tiers behind it. The phase numbers here leave the existing roadmap IDs intact.

A free player can train for years, compete fairly and invite friends. Plus gives players a distinctive
identity and helps them understand their training every week. A player who never generates another
workout should still have a reason to renew.

## 1. Simplify the offer

| Feature | Free | Plus |
| --- | --- | --- |
| Monthly | Free | 49 SEK or €4.99 |
| Annual | Free | 399 SEK or €39.99 |
| Logging, offline use, routines, raw workout history, records and export | Unlimited | Unlimited |
| XP, ranks, quests, badges, social features and leaderboards | Full access | Full access |
| Exercise charts | Last 90 days | All time |
| AI workout drafts | Three lifetime tries | 15 per rolling 30 days, counted separately |
| Avatars and cards | Standard and earned | Also includes exclusive designs |
| Weekly report | Activity and milestones | Comparisons and personalized observations |
| Advanced analytics | Basic statistics | Additional analysis as it ships |

- [x] Keep LITE, PLUS and MAX available internally. Offer only PLUS with monthly and annual billing.
  Record the change in a new decision before switching the storefront. Preserve existing grants.
- [x] Change Plus drafts from 10 to 15. Update backend settings, mobile/src/membership/plus.ts,
  tests, landing page and purchase copy together.
- [ ] Validate the 15 drafts against real costs.
- [x] Keep [decision 46](decisions/0046-plus-sells-tools-and-looks-never-the-game.md) intact.
  Never sell XP, streak protection, faster reviews, rank, leaderboard placement or easier checks.
- [ ] Ask new testers to explain the difference after ten seconds on the offer screen.
  Check they know what remains free and what they would pay at renewal.

## 2. Make premium artwork worth wearing — Done

Implemented in [player looks](player-looks.md). Device and beta checks are tracked separately.
Each Plus portrait includes a matching frame. The earned rank remains a separate emblem.

### Avatars

- [x] Include 12 standard, 12 premium and six achievement-exclusive avatars at launch. Reserve
  prestige rewards for accomplishments. Include people, creatures and abstract designs.
- [x] Give each premium character a unique silhouette, focal point, material treatment, layered
  lighting, background and integrated frame. A recolour, gold rim or Plus badge alone fails review.
- [x] Simplify the frame on small portraits to keep the face readable.
  At profile size, reveal texture, reflections and character-specific details. Keep motion optional.
- [x] Use bundled WebP portraits alongside the original SVG animals.
- [x] Show the equipped look on profiles, leaderboards, feeds, comments, follower lists, shared
  workouts, record announcements, celebrations and share images. Respect existing visibility rules.
- [x] Build a gallery with names, collections, unlock conditions and a full-screen preview on the
  player's actual profile. Previewing leaves the saved look unchanged. Validate every equip on the server.

| Concept | Defining detail | Optional motion |
| --- | --- | --- |
| Inferno | Obsidian armour split by molten seams | Rising embers |
| Glacier | Fractured crystalline armour | Moving frost reflections |
| Ronin | Swept helmet and layered fabric | Red leaves |
| Astral | Constellations inside a cosmic figure | Drifting stars |
| Titan | Carved stone guardian | Pulsing runes |
| Phantom | Deep hood with a violet outline | Dissipating smoke |
| Solar | Radiant celestial guardian | Shifting rays |
| Cyber | Athlete in luminous armour | Circuit pulses |
| Wildheart | Branching antlers and bark armour | Falling leaves |
| Abyss | Deep-sea creature with luminous fins | Floating particles |
| Storm | Jagged storm-cloud mantle | Soft illumination |
| Ember Fox | Flame-shaped tail around the face | Swaying tail |

**Beta acceptance test.** Randomize pairs of standard and premium avatars, hide prices and badges,
and disable motion. Ask which looks premium and separately which the tester would equip. Repeat at
list and profile sizes in both themes. Target 80% correct identification and a majority preference
for the premium set. Record sample size, results by design and reasons for rejection. If testers
recognize a paid design but would never wear it, revise it before expanding the collection.

### Level cards

- [x] Ship at least three free and eight premium styles. Give each a distinct composition, border,
  illustration and typography. Keep the earned rank emblem, level and XP accurate and legible.
- [x] Preview with the player's avatar, username, rank, level and XP. Let them
  inspect, equip, revert and export a high-resolution static card. Preview exactly what will be shared.
- [x] Cache artwork and use static thumbnails in lists.

**Release checks still open.** Use the [device checklist](player-looks.md#release-checks-on-real-devices)
for large text, legibility, sharing, reduced motion and scrolling performance. The beta preference
test above still needs players.

| Design | Art direction | Design | Art direction |
| --- | --- | --- | --- |
| Obsidian | Polished black stone and gold inlay | Supernova | Nebula and star field |
| Molten | Volcanic fissures | Aurora | Northern lights |
| Holographic | Iridescent foil | Cyberpunk | Neon skyline |
| Frozen | Crystal edges and snow | Ancient | Engraved runes |

**First update.** Add profile backgrounds, independently selectable frames, accent palettes, alternate app icons, selectable
completion and level-up effects, and six featured achievements instead of three. Keep earned frames
available to everyone who earned them.

## 3. Turn training history into useful answers

Built, with what each number means in
[decision 52](decisions/0052-training-analysis-counts-and-does-not-judge.md).

- [x] Extend the existing exercise history screen. Give free players 90 days of charts and keep
  all raw sessions accessible. Test either side of the cutoff and after subscription expiry.
- [x] Let Plus players compare custom periods, inspect a point and open the contributing workout.
  Start with volume, average working weight and estimated one-rep max. Explain formulas and units.
- [x] Add progression rates, personal record timelines, consistency calendars, session duration,
  exercise frequency, strength relative to body weight with consent, and plateau indicators.
  Show how many comparable sessions support a trend. Label estimates and distinguish missing data from zero.
- [x] Verify edits, deletions, unit conversions, sparse history and comparisons against a zero baseline
  with fixed examples. Recalculate affected charts without changing anyone's earned progress.
  A finished workout cannot be edited and weights are in kg only, so there is nothing to test for those two yet.

**Muscle analysis (built).** Map each exercise to primary and secondary muscles. Document how indirect sets
count and show them separately. Calculate totals in the backend. Let players tap front and back diagrams
to inspect contributing exercises, frequency and changes by week, month or custom range. For example,
show 16 direct chest sets versus 12 previously, with a link to all 16 sets. Give the same information
in an accessible table. Avoid inferring injury risk or recovery from volume alone.

## 4. Give subscribers a useful report every week

- [x] Summarize workouts, time, XP, levels, records and quests for everyone.
- [x] Add Plus comparisons, strongest improvements, muscle distribution, consistency, plateau
  indicators and upcoming milestones. Link every observation to its underlying sessions.
- [x] Calculate numbers deterministically. Optional AI wording must preserve the facts. Generate
  a useful report with AI disabled and avoid generic praise or guilt about missed workouts.
- [x] Use local week boundaries, store one snapshot per player and period, and handle retries,
  daylight-saving changes, corrections and deletions. Make notifications optional.
- [x] Add an archive and let players select individual statistics to share. For a first week,
  show the baseline and explain when comparisons become available.

**Built** ([decision 53](decisions/0053-a-weekly-report-is-written-once-and-kept-true.md)). No AI wording: every
sentence is written by code, so nothing is there to keep the facts. A week without training has no report.

Example for a player with sufficient history:

> Your estimated bench press maximum rose from 95 kg to 102 kg over eight weeks.
> You logged 18 direct chest sets and eight direct back sets this week. Your four-week
> averages were 14 and 12. You're 420 XP from your next Strength level.

**Later reports.** Add monthly and yearly recaps with favourite exercises, strongest improvement,
volume, training days, XP, ranks and achievements. Give everyone a shareable annual recap and
offer Plus players historical comparisons, more detail and exclusive layouts.

## 5. Expand AI assistance in stages

1. Validate the existing generator with real requests covering time, equipment, goals, experience,
   location, exclusions, preferences and recent sessions. Explain selections and keep every draft editable.
   Twenty written requests were sent on 2026-12-21 (`./gradlew coachTrial`, roadmap step 14.3); requests
   from testers are next.
2. Allow replacement of one exercise while preserving the player's constraints and other edits.
3. Build multi-week programs with weekly schedules, alternatives, sets, reps and progression rules.
   Test a four-day program with 60-minute sessions and an upper-body focus.
4. Use recent training to suggest today's workout. Explain which sessions influenced it.
5. Offer schedule adjustments after missed sessions and reviews of stalled progression. Show a
   before-and-after preview and require explicit approval before applying changes.

- [ ] Preserve [decision 48](decisions/0048-the-ai-proposes-a-workout-and-is-told-little.md).
  Validate catalogue entries and bounds. Respect consent withdrawal. Avoid medical, injury or diet advice.
  Review consent and data handling before sending lifted weights, body weight or new personal data.
- [ ] Show remaining drafts and the next replenishment date. Failed drafts consume no allowance.
  Test duplicate requests, timeouts, retries and simultaneous requests at the limit.
- [ ] Measure cost per successful draft, including failed attempts. Set spending limits and define
  the cost in tries of each new action before offering it. Keep saved programs usable after expiry.

## 6. Let players try the benefits before buying — Storefront implemented

- [x] Swipe through portraits and card styles, then try them with the current player's progress
  without saving. Label fictional data in the interactive chart, weekly comparison and AI draft.
- [x] Compare Free and Plus side by side. Read localized monthly and annual prices from the
  iOS storefront when configured. Show the total charge, monthly equivalent and savings.
- [x] Preserve the entry points from Profile, a premium preview, the history limit and exhausted
  AI tries. Going back returns to the preview or form. Keep workouts and rewards uninterrupted.
- [x] Keep purchasing unavailable and label restoration as unavailable until billing is connected.

**Integration follow-ups.** The report detail offers Plus in place of the comparisons (phase 4). Configure the two store
products and check renewal, purchase restoration and management in phase 7. See [membership](membership.md).

## 7. Test billing and expiry end to end

- [ ] Connect RevenueCat and Apple purchases. Test monthly and annual purchase, restore, renewal,
  cancellation, grace periods, billing recovery, expiry and refund in the sandbox.
- [ ] Verify access on the server. Replay duplicate and out-of-order events. Test two devices,
  account switching, offline use and reconnection without losing workout logs.
- [ ] Cancellation keeps access until the paid period ends. On expiry, return to the free chart
  range, basic reports and any unspent free AI tries. Keep logs, records, earned rewards, saved
  workouts and programs. Revert to preferred free art, remember premium choices and restore them
  on resubscription. Verify what another player sees after each transition.
- [ ] Update terms, privacy, store copy and landing page. Verify purchase restoration and every
  advertised benefit on a phone before enabling MEMBERSHIP_ENABLED.

## 8. Keep the collection fresh

Test a sustainable schedule of one or two avatars and one card monthly, a free or earned cosmetic
every one to two months, a seasonal collection quarterly and an analytics improvement every two
to three months. Keep earlier subscription collections available. Try Winter's Wrath, Sakura,
Solar Eclipse, Cyber Athletics, Underworld or Nordic Legends. Adjust the pace based on actual use
and production time. Avoid promising a cadence until the team can sustain it.

## 9. Measure value from launch

- [ ] Measure unique visitors who preview, equip, open a report, inspect a chart, generate a draft,
  save it and complete the workout. Record the feature that led to purchase. Exclude private workout
  text, prompts and health details from commercial events.
- [ ] Track purchases per unique storefront visitor, free-to-paid conversion by signup cohort,
  monthly renewals, cancellations, annual share, revenue per active user and AI cost per subscriber.
  Separate test grants and restored purchases from new sales.
- [ ] Review at 30 and 90 days. Compare cosmetic use after preview, repeat report readership,
  chart use and AI-assisted workouts completed. Check free workout completion and retention too.
- [ ] Interview players who decline or cancel. Investigate Lite if players want charts and looks
  without AI. Revisit Max if regular users repeatedly reach the allowance and want more.

## 10. Evaluate permanent cosmetics later

After validating demand, test individual avatars at 19 SEK, cards or animated frames at 29 SEK
and collections at 49–79 SEK. Clearly identify permanent purchases and subscription access.
Restore owned items independently of Plus. Keep achievement rewards exclusive to gameplay.
Avoid loot boxes, virtual currencies and paid competitive advantages.

## Delivery order

| Milestone | Work to complete |
| --- | --- |
| Before launch | Agree on the offer, prototype and test art, build ownership and previews, deliver avatars and cards, chart access, weekly reports and validated AI drafts |
| Before charging | Verify storefront, billing lifecycle, analytics, real-device tests, disclosures and release switch |
| First update | Advanced analytics, muscle visualization and expanded profile customization |
| Second update | Multi-week programs and monthly and yearly recaps |
| Later | Adaptive assistance, further collections and permanent purchases if demand supports them |

At each release, confirm a free player can still finish a workout, earn the same rewards, compete,
share progress and access their own history. Verify every paid claim against the release build.
