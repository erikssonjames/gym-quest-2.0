# 30. The game's art is drawn from numbers, in the app

The roadmap asked section 10 for a custom SVG set for ranks, quest categories and badges. It left
no question open, but four had to be settled before anything could be drawn: where a drawing
lives, what a rank looks like, what a badge looks like when it has any number of tiers, and what a
"quest category" is.

**Decision.**

- **A drawing is data, worked out from a few numbers.** Everything is in `mobile/src/ui/art`, as
  plain TypeScript that imports neither React nor React Native: a rank emblem is a list of filled
  shapes in a 64-unit box, a glyph is a list of lines on Lucide's 24-unit grid. The app draws them
  with `react-native-svg`. `pnpm art` (`scripts/render-art.mjs`) draws the same files in Node, as
  SVG files and as sheets of the whole set on the light and the dark card, to look at while
  drawing. Nothing it writes is committed. No image files, and nothing is drawn twice, as the mark
  still is.
- **A rank is one shield that gains something.** All eleven share the shield, in the material the
  rank is named after. Novice is the plain shield. Bronze, Iron and Steel carry one, two and three
  chevrons. From Silver on it is the four-point star of the reward layer; Gold adds wings, Diamond
  a cut stone, Master a crown, Champion two more stars, and Legend stands in front of rays. Colour
  tells the ranks apart at 24px, and the ornaments at a size where they can be seen.
- **An emblem brings its own colours.** They are the colours of bronze, steel and gold, not
  tokens of the design system, and are the same in both themes: every emblem has a dark edge for
  the light theme and a light face for the dark one. This is the one place besides the mark where
  colour does not come from `global.css`, and they are written in `art/ranks.ts`, never in a
  screen. A rank's emblem is not a reward moment: it never glows by itself. The level-up screen
  puts its halo behind it.
- **A rank is found by its `id`,** which the backend has sent since section 4. A rank this build
  has no emblem for (a later version of the rules can name one) gets the plain shield, and a test
  holds the emblems against the ranks in `backend/src/test/resources/progression/rules.json`.
- **A badge is a ring of its tiers around what it counts.** The design system gives tiers one
  colour, because a badge has any number of them. So the emblem has an arc per tier, filled for
  the tiers reached, around a disc with the badge's icon. Locked it is neutral, with a tier it is
  `xp` on `xpSoft`, and with every tier reached the disc is filled. Its colours are tokens.
- **A badge leads with what it counts, and the four specialists with their skill.** The backend
  says what a badge counts but not in which skill, so `push-specialist` and its three siblings are
  found by `id`. Every other badge, and one this build has never seen, leads with its metric.
- **A quest's category is what it counts,** as it was. Seven icons: workouts, sets, reps, held
  time, training days, skills and the streak. A skill quest counts nothing and leads with the
  skill it is a feat of, not with a camera.
- **HeroWeight draws the icons no icon set has.** Sets are a tally, reps a bar that goes up and
  comes down, and the skills trained four diamonds. Push is a barbell with an arrow away from the
  body, pull the bar of a cable with an arrow towards it, legs a pair of legs and core a waist. A
  first set drew the skills as figures (a push-up, a pull-up, a squat, an L-sit) and was thrown
  out: at 20px a body is a few crossing lines. They are made with Lucide's own `createLucideIcon`, so they take
  colour, size and line exactly as the icons next to them, and reach a screen through
  `app-icon.tsx` under the name of what they mean. Workouts, held time, days and the streak keep
  Lucide's dumbbell, timer, calendar and flame: they already say it.
- **The way ahead is shown.** `GET /api/v1/progression` lists every rank (`ranks`), and `/ranks`
  shows them all in full colour, with the player's own marked. A rank that is not reached yet is
  not greyed out: what it looks like is the reason to want it.

**Why.**

- Art as numbers costs nothing to ship, scales to the 144px of the level-up screen and the 24px
  beside a name, follows the theme where it should, and can be changed in a pull request that
  shows what changed. Image files would have needed a build step and a second set for the dark
  theme.
- One silhouette makes the ranks a ladder: the eye compares what is on the shield, not eleven
  unrelated pictures. It also keeps the set small enough to draw well.
- The colours of the ranks could not be tokens without adding some forty of them for one
  component, and a medal that changes colour with the theme is not the same medal.
- The ring makes the tier visible without a second colour scale, and works for four tiers as for
  seven.
- A bar and an arrow say "pull" better than the arrow alone did, and a pair of legs says "legs"
  better than footprints.

**What it costs.**

- The emblems are flat shapes. There are no gradients and no shading beyond two tones, and nothing
  a designer would call illustration. They can be redrawn later without touching a screen.
- The script that draws the sheets carries a copy of the design system's colours.
- A badge for one skill is tied to its `id` in the app. A new one needs a line in
  `quests/labels.ts`, or `Badge` has to say its skill.
- The skill quests share four icons between nine feats. A handstand leads with a barbell.
- Nothing has an emblem on the leaderboards, in comments or in a notification.
