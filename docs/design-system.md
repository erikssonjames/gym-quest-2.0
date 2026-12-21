# Design system

The HeroWeight design system is the reference for how the app looks and reads: colour, type, spacing,
shape, icons, the reward layer and the wording. It is kept as a design-system artifact in Claude
("HeroWeight"), where its tokens and components can be browsed with live previews:
<https://claude.ai/artifact/1toXjkeGRT6MrwrC3Ld9WT>. This page says where each part of it lives in the
code. [Decision 13](decisions/0013-gluestack-on-uniwind.md) explains the libraries.

## Where things are

| Part | In the code |
|---|---|
| Colours, both themes | `mobile/src/global.css`, under `@variant light` and `@variant dark` |
| Radius | `mobile/src/global.css`, under `@theme` |
| Type scale | the variants of `Text` in `mobile/src/ui/text/styles.tsx` |
| Components | `mobile/src/ui/` |
| Game components | `mobile/src/ui/game/` |
| Icons | `mobile/src/ui/app-icon.tsx` |
| The game's art: rank emblems, badge emblems, HeroWeight's own icons | `mobile/src/ui/art/` (the drawings), `RankEmblem` and `BadgeEmblem` in `mobile/src/ui/game/` |
| The mark | `mobile/src/ui/brand-mark.tsx` in the app; `mobile/scripts/render-brand.mjs` for the icon, splash and favicon |
| Tab bar | `mobile/src/navigation/tabs.ts` says what is on it. `mobile/src/app/(app)/(tabs)/_layout.ios.tsx` is the system's own bar on an iPhone, `_layout.tsx` the app's on Android and in the browser ([decision 43](decisions/0043-the-iphone-draws-its-own-tab-bar.md)) |
| Numbers and dates | `mobile/src/lib/format.ts` |

## Colour names

The design system names colours by role. The code uses the names gluestack-ui components expect, so a
component copied from gluestack works without renaming. A colour utility is the code name:
`bg-primary`, `text-muted-foreground`, `border-input`.

| Design system | Code | Used for |
|---|---|---|
| `bg` | `background` | the screen behind every card |
| `surface` | `card`, `popover` | cards, inputs, dialogs |
| `surfaceAlt` | `secondary`, `muted`, `accent` | secondary button, tracks, neutral tiles |
| `text` | `foreground` | titles, headings, body copy |
| `textMuted` | `muted-foreground` | metadata, labels, placeholders |
| `border` | `border` | the hairline around cards |
| `borderStrong` | `input` | the edge of an input or other control |
| `primary`, `primaryText`, `primarySoft` | `primary`, `primary-foreground`, `primary-soft` | the one main action, the active tab. Teal since the user test; the artifact still shows the orange it had before |
| `xp`, `xpText`, `xpSoft`, `xpBright` | `xp`, `xp-foreground`, `xp-soft`, `xp-bright` | XP, levels, badges, rewards |
| `success`, `successSoft` | `success`, `success-soft` | a claimed quest |
| `danger` | `destructive`, `destructive-foreground` | destructive actions, validation errors |
| not in the artifact | `record`, `record-soft` | records and leaderboards: gold |
| not in the artifact | `streak`, `streak-soft` | the week streak |
| not in the artifact | `unread`, `unread-foreground` | the dot or number on something not seen yet |

## Sizes

Spacing uses Tailwind's 4px scale: `1`, `2`, `3`, `4`, `6` and `8` are the design system's `xs`, `sm`,
`md`, `lg`, `xl` and `xxl`. Cards are `rounded-lg`, buttons, inputs and icon tiles `rounded-md`, chips
and bars `rounded-full`. Buttons and inputs are `h-13` (52px); list rows are at least `min-h-16`.

## Rules for screens

- Wrap a screen in `Screen`, start it with a `ScreenHeader`, and group the rest in `Section`s. A tab,
  and a player's profile, has a `TopBar` in `Screen`'s `header` instead: one thin row that stays at
  the top, with the name in `barTitle` (22px) and what to do from there as `BarButton`s, icons without
  a fill, centred on the title. What the screen is for starts right under it.
- Text goes through `Text` with a `variant`. A screen does not set a font size or weight.
- A colour comes from a token class. No hex values and no Tailwind palette colours (`bg-red-500`).
- An icon is asked for by meaning: `<AppIcon name="email" />`, `<IconTile name="phone" />`. Add the
  meaning to `app-icon.tsx` first.
- A form field is a `TextField` or a `CodeInput` bound to a TanStack Form field; the button that sends
  the form is a `SubmitButton`.
- A destructive action is confirmed in an `AlertDialog`.
- A link to a screen with a parameter is written as an object, so the typed routes can check it:
  `href={{ pathname: '/sessions/[id]', params: { id } }}`.
- A list is one `Card size="flush"` of `ListRow`s split by `Divider`s; with nothing in it, the card
  holds an `EmptyState`. A screen whose data failed to load returns an `ErrorState` alone.
- Numbers, XP, weights and dates are written by the functions in `src/lib/format.ts`.
- What cannot be used yet is disabled or left out. No placeholder or "coming soon" text.
- Check a new screen in both themes.

Added for operations, not (yet) in the design system artifact: the icons `operations`, `job`,
`events` and `database`, and `CrashScreen` (`crash-screen.tsx`), which the router shows in place
of the whole app when a screen failed to draw. It is neutral like every error that is not the
person's own doing, stands without anything the app sets up around its screens, and offers one
thing, `Try again`, with the id of this launch as the reference. On the admin's Operations
screen a check or a job that is well has a `success` tile, and one that needs a look a `danger`
one: there `danger` is the reading of an instrument, not an action. The connected pieces are in
`mobile/src/operations`: `labels.ts` turns what the API sends into the lines the rows show.

## Game components

| Design system | In the code |
|---|---|
| `LevelCard` | `LevelCard` in `game/level-card.tsx` |
| `QuestCard`, `QuestRow` | `game/quest-card.tsx` |
| `XpChip`, `HeldChip`, `StreakChip`, tier chip | `game/chips.tsx` (`TierChip`) |
| `SessionCard`, `BadgeCard` | `SessionRow` and `BadgeRow` in `game/rows.tsx` |
| `RewardEarned`, the glow, sparkles | `RewardEarned`, `Halo`, `Sparkles`, `RewardAmount` in `game/reward.tsx` |
| `LevelUp` | `LevelUp` and `LevelUpModal` in `game/level-up.tsx` |
| `ProgressBar` | `progress-bar.tsx` |
| `ListRow`, `Stat` | `list-row.tsx` |
| `EmptyState`, `ErrorState` | `states.tsx` |

Added for progression, not (yet) in the design system artifact: `SkillRow` (one skill with its level
and bar) and `XpRow` (XP that was paid, as a line in a list card), both in `game/rows.tsx`. The
connected pieces are outside `ui`: `PlayerLevelCard` and `LevelUpWatcher` in `mobile/src/progression`.

Added for integrity: `HeldXpRow` (`game/rows.tsx`, XP that waits for a review, in the place of the
`XpRow`) and `NoteList` (`note-list.tsx`, a few sentences that explain something, each behind a
small icon). Both are neutral like the `HeldChip`: held XP is not an error and not yet a reward, so
it is never `danger`, never `xp`-coloured, and gets no earned moment.

Added for moderation and video, not (yet) in the design system artifact: `VideoPlayer`
(`video-player.tsx`, one video with the phone's own controls, in a frame that keeps its shape) and
a `multiline` `TextField` (a box of a few lines, for a paragraph of the person's own words). The
connected pieces are outside `ui`: `SanctionCard`, `ReasonDialog` and `BannedScreen` in
`mobile/src/moderation`, and `VideoPanel` in `mobile/src/media`. A sanction is shown like held XP:
neutral, never `danger`. It states what happened and why, and the only coloured thing on the card
is `Lifted`.

Added for training, not (yet) in the design system artifact:
 `SetRow` (`set-row.tsx`, one
set of a finished session), `SetEntryRow` (`set-entry-row.tsx`, a set while logging: two fields and the
tick, 40px a row), `SessionList` (`session-list.tsx`, the inside of a list card of sessions), `Stepper`
(`stepper.tsx`, a small number set by stepping) and `SearchField` (`search-field.tsx`).

Added for quests, not (yet) in the design system artifact: the icons `countReps`, `countHold`,
`countDays` and `countSkills` for what a quest counts. The connected pieces are outside `ui`, in
`mobile/src/quests`: `TodaysQuests` (the list card on Train) and `useQuestBoard`, which holds the
board still while a claimed card celebrates. `labels.ts` there turns a quest or a badge from the
API into the plain values `QuestCard`, `QuestRow` and `BadgeRow` take.

Added for records, not (yet) in the design system artifact: `RecordRow` (a personal record as a
line in a list card) and `LeaderboardRow` (one place on a leaderboard, with the place where a
row's icon would be), both in `game/rows.tsx`; `Segmented` (`segmented.tsx`, one choice out of two
or three that takes effect at once: the division); and the icons `personalRecord` and
`leaderboard`. A record pays no XP, so its amount is bold and never `xp`-coloured; the tile
of a record that was just set is `record`. On a leaderboard the reader's own place is the one row with
colour, `primary`, as the player's own things are. The connected pieces are outside `ui`:
`labels.ts` in `mobile/src/records` turns a record or a place from the API into the plain values
the rows take, and `VideoProof` in `mobile/src/media` is the whole way from picking a video to
handing it in, for a skill quest or a leaderboard.

Added for other players, not (yet) in the design system artifact: the icons `feed`,
`notifications`, `comment`, `follow`, `following`, `privacy`, `share`, `report`, `play`, and the
three reactions `reactRespect`, `reactFire` and `reactStrong`; a `titleLines` on `ListRow`, for a
row whose title is a sentence (a notification); and an `href` on `LeaderboardRow`, which opens
the video a place rests on. The connected pieces are outside `ui`, in `mobile/src/social`:
`PostCard` (one post, with the reactions and the way to the comments), `PlayerList` (the inside
of a list card of players) and `ReportDialog`. A post about XP (a level, a reward) has an
`xp`-coloured tile, a shared session a `primary` one, and a record or a place on a board a
`record` one. The reader's own reaction is the one chip with colour, `primary`. An unread
notification has a `primary` tile; reading it makes it neutral. Something that is switched on or
off at once is a `Segmented` of two: `Public` and `Private`, `On` and `Off`. An agreement the person
gives themselves (to the terms, to their body weight being kept) is a `CheckRow` (`check-row.tsx`):
a box to tick next to the sentence it stands for, which can hold links. It takes effect with the
button below it, never by itself.

Added as the game's art, not (yet) in the design system artifact
([decision 30](decisions/0030-the-art-is-drawn-from-numbers-in-the-app.md)):

- `RankEmblem` (`game/rank-emblem.tsx`) takes the rank's `id` and a `size`. It leads a row at
  40, stands at 48 on a profile and in the list of ranks, at 56 beside a player's name, and at 144
  on the level-up screen. It is the one thing in the app with colours of its own: bronze is
  bronze in both themes. It never gets a tile behind it and never glows by itself.
- `BadgeEmblem` (`game/badge-emblem.tsx`) takes the badge's `icon`, its `tier` and its
  `tiers`. It replaces the round icon tile of a `BadgeRow`: neutral while locked, `xp` on
  `xpSoft` with a tier, a filled `xp` disc with every tier reached.
- The icons `countSets`, `countReps`, `countSkills`, `skillPush`, `skillPull`, `skillLegs`
  and `skillCore` are HeroWeight's own (`art/glyphs.ts`). A new one is drawn on a 24-unit grid
  with a round 2-unit line, like Lucide's, and given a meaning in `app-icon.tsx` like any other.
- The level-up screen takes a `rank`. With one, the emblem stands where the disc does and the
  heading names the rank.

Added after the first walk through the user test, not (yet) in the design system artifact:

- **The level card is made of its rank.** `LevelCard` takes the `rank` and the `nextRank`; what each
  rank is made of is data in `art/rank-cards.ts`, with colours of its own like the emblems. Novice
  is plain. Past level 100 the card gains a star every 25 levels, five in all, and changes colour
  with each. A test checks that every text can be read on every part of its surface.
- **A rank that is not reached** is drawn `dull`: the same emblem without colour.
- **Sections that stand together look different.** A `Section` takes an `icon`, a `tone` and a short
  `note`. Quests lead with a `ProgressRing`, sessions with the date as a calendar leaf.
- **A reward to claim is the loudest thing on a screen:** the `ClaimBanner` on Train, a tinted card
  with a filled button on Quests, and a number in `xp` on the tab (on an iPhone in the system's red,
  like every badge there).
- **Unread** is `UnreadCount` (things that want something from the player) or `UnreadDot` (things
  that are only new), in `unread.tsx`. `mobile/src/unread` decides which: `news.ts` compares what
  is there with the mark the player left, and `seen.ts` keeps the marks on the phone. A screen of
  such a part calls `useSeeing`.
- **Every kind of post has a shape of its own** (`game/post-body.tsx`): a session is figures over a
  list, a level is the card of its rank, a reward is `xp`, and a record and a place on a board are
  `record`.
- **A player is led by their face.** `Avatar` (`avatar.tsx`) draws the picture or a drawing from
  `art/avatars.ts`; `PlayerAvatar` in `mobile/src/social` knows which it is for a player. It is
  decoration: the name always stands next to it as text.

Added with the rows to tick ([decision 41](decisions/0041-a-set-is-a-row-to-tick.md)):

- **A screen that is worked on is dense.** `Screen` takes a `bar` that stays at the top in the place
  of a `ScreenHeader`, and then sets its cards 8px apart. The session screen is the only one. Its
  fields are 36px tall, not 52, so that five sets take a quarter of a phone's screen. It should not
  get lower than that: a tick is hit with a tired hand.
- **`primary` follows what is to be done next.** While sets are left it is the tick of the next one,
  and `Finish` is a secondary button. With nothing left to tick `Finish` is the main action.

Added with the exercise history:

- **A change over time is a `LineChart`** (`line-chart.tsx`): one measure, one line in `primary`, one axis
  with at most four hairlines. Two measures are two charts, never two lines or two axes. It marks one
  point, the latest until another is touched, and the screen writes that point out above the chart:
  numbers are text in text colours, never on the line. Everything it shows is also in a list below it.

Added with the training analysis:

- **Days on a calendar are a `TrainingCalendar`** (`training-calendar.tsx`): up to six weeks as a calendar with
  the numbers of the days, more as a strip with a column for each week. A day was trained or it was not, so
  it has one colour and no shades.
- **The body is a `BodyMap`** (`body-map.tsx`): front and back, one colour, `primary`, in four steps by how the
  muscle's direct sets compare with the most any had. Only worked along is an outline and not a fifth step.
  It has a legend, and never stands without the list that says the same in numbers.
- **A day is picked with a `DateField`** (`date-field.tsx`), a field that unfolds a calendar. It and the
  training calendar draw their days with `DayGrid`.
- **A number next to what it was** is a row: the name over `Before: …` on the left, the number over the change
  on the right. The change is never red or green: fewer sets can be what somebody wanted. What was never
  measured is `No data`, and not 0.

Added with the AI workout builder:

- **More than three short choices, any number of them, or one that waits for a button are `ChoiceChips`** (`choice-chips.tsx`). Two or three
  that take effect at once are still `Segmented`. A chosen chip has a tick besides its colour.
- **What an AI made says so,** with the badge `Made by AI` next to its name, and the icon `ai` (sparkles) is
  used for nothing else.

To look at the art outside the app, run `pnpm art` and open `mobile/art-preview/`: every emblem
and icon on the light and the dark card, at the sizes the app uses, and each as an SVG file.

Where the code differs from the artifact: the `StreakChip` takes `weeks`, and the stat reads
`Week streak`. A `BadgeRow` leads with a `BadgeEmblem`, not an icon tile, and takes `tiers`. The streak counts weeks, not days
([decision 25](decisions/0025-the-streak-counts-weeks-in-the-players-own-time.md)). No quest or
badge counts kilograms, so `countVolume` is only used by the gallery
([decision 24](decisions/0024-quests-count-workouts-and-are-claimed.md)). A skill quest is a
`QuestRow` that opens its own screen, where the `QuestCard` sits above the video.

- A game component takes plain values (`level`, `xp`, `progress` from 0 to 1) and formats them
  itself. It does not fetch and does not know the API's types.
- A `QuestCard` plays its earned moment by itself when its `state` turns to `claimed` while it is
  on screen. The screen decides which one card gets `glow`.
- A moment plays once, and only for news. `useEarnedMoment(earned, owed)` replays nothing that
  was already earned when the screen appeared, unless the caller says the moment is still owed:
  a workout that was paid while its screen was closed, a badge's tier the phone has not shown.
  The screen that shows the moment marks it as shown.
- The glow is a `Halo` placed first inside a `relative` wrapper around the card. Its strength per
  theme (the design system's `glow-ready` and `glow-earned`) is in `game/reward.tsx`, because a
  shadow cannot be a colour token.
- Motion uses Reanimated and always asks `useReducedMotion`: with the setting on, the halo, the
  sparkles and the final amount stand still.
- To look at them, open `/gallery` in a development build (linked from Profile). It has a theme
  switch. Add a component there when you add one here.

## The mark and the app icon

The mark is drawn twice from the same numbers: by `BrandMark` in the app, and by
`scripts/render-brand.mjs`, which writes the app icon, the Android adaptive icon, the iOS icon
layer, both splash images and the favicon. After changing it, run `pnpm brand` and commit the images.

## Adding a gluestack component

gluestack's installer stalls on Windows, so copy by hand: take the component's folder from
`apps/starter-kit-expo-uniwind/components/ui/` in <https://github.com/gluestack/gluestack-ui>, put it
in `mobile/src/ui/<name>/`, change `@/components/ui/` imports to `@/ui/`, install the packages it
imports, and restyle its `tva` definitions to the tokens above.
