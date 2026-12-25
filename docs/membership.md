# Asking about HeroWeight Plus

What a feature uses when something in it is only for members. The offer is in
[decision 51](decisions/0051-only-plus-is-offered.md), what each tier has in
[decision 49](decisions/0049-plus-comes-in-three-tiers.md), and what may never be sold in
[decision 46](decisions/0046-plus-sells-tools-and-looks-never-the-game.md).

Three rules hold for all of it:

- **The backend decides.** The app uses what it knows to draw a lock, never to let somebody through.
- **Ask each time.** Plus ends by a date passing, and no event tells. Never store or copy the answer.
- **`membership` knows who has which tier, and not what is in it.** The module that has the thing
  names the tier, in one place.

## Who has what

| | No Plus | `LITE` | `PLUS` | `MAX` |
|---|---|---|---|---|
| On offer | yes | no | yes | no |
| Charts of each exercise | last 90 days | all time | all time | all time |
| Training analysis | | yes | yes | yes |
| Weekly report | what the week came to | and next to the weeks before | the same | the same |
| Supporter avatars | | yes | yes | yes |
| Level card styles | | | yes | yes |
| Workouts built with AI | 3 ever | 3 ever | 15 in 30 days | 30 in 30 days |

## In the backend

| To ask | Use |
|---|---|
| Let members of any tier through, refuse the rest | `membership.Memberships.require(userId)` |
| Which tier a player has now, where the tiers differ | `Memberships.tierOf(userId)` |
| The same for a whole page of players at once | `Memberships.activeTiers(userIds)` |
| Whether the player is shown that Plus exists | `Memberships.isShownTo(userId)` |

`require` answers 402, a problem document with the code `membership_required`.

**Looks are asked about in one place,** `cosmetics.PlayerLooks`. It knows every avatar and card style by name and
which of them are free, earned or part of Plus, and checks a choice when it is made and again each time
a player is shown. `identity` keeps the choice and cannot depend on `membership`, so it declares
`identity.AppearancePolicy` and `cosmetics` implements it. What happens when Plus ends is in
[player-looks.md](player-looks.md).

## In the app

From `mobile/src/membership`:

| To know | Use |
|---|---|
| The player's membership | `useMembership()` in `api.ts`: `shown`, `active`, `tier`, `until` |
| Whether what comes with a tier is the player's | `includes(membership, tier)` |
| What to list for a tier, or for this player | `featuresOf(tier)`, `tiersShownTo(membership)` |

- Show nothing of Plus unless `membership.data?.shown`.
- What is locked can be seen, with a button to `/plus`. Nothing pops up. A whole screen that is locked shows
  `PartOfPlus` (`part-of-plus.tsx`) in its place.
- Still handle a refusal: Plus can end while the screen is open.
- Something new in Plus is a feature in `TIERS` in `plus.ts`. Until it is built it has `ready: false`, which
  shows it as `Coming`.

## Trying it

An admin gives any tier under `Find a player` (`PUT /api/v1/admin/memberships/{userId}`). In the user test
`member` has Plus and `lapsed` had it until two days ago ([user-test.md](user-test.md), K).

## Storefront

The Plus screen is a preview. On iOS, set EXPO_PUBLIC_REVENUECAT_IOS_KEY to the public SDK
key for a project whose current offering contains only the Plus monthly and annual packages.
Rebuild the native app after adding react-native-purchases. No key is required to browse.

`react-native-purchases` stays on 11.1. From version 12 its iOS half installs through Swift Package Manager only,
and EAS builds this app with CocoaPods, where the pod it needs does not exist: the build stops at `pod install`.

The app reads the two localized store prices and compares matching currencies and periods.
It never uses the proposed SEK or EUR prices as a substitute for missing products.

There is no checkout or entitlement change here. Phase 7 owns the account link, server
verification, purchases and restoration. The existing Apple subscription management link
opens system settings. Other platforms and unconfigured devices keep the preview available.
