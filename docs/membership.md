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
| History of each exercise | | yes | yes | yes |
| Supporter avatars | | yes | yes | yes |
| Level card styles | | | yes | yes |
| Workouts built with AI | 3 ever | 3 ever | 15 in 30 days | 30 in 30 days |

## In the backend

| To ask | Use | Without it |
|---|---|---|
| May this player put on a supporter avatar | `identity.SupporterAvatars.require(userId)` | 402 |
| May this player choose a card style | `progression.card.CardStyleAccess.require(userId)` | 402 |
| Is a chosen card style shown right now | `progression.card.CardStyleAccess.allows(userId)` | `false` |
| Something new, from a tier up | `membership.Memberships.require(userId, Tier)` or `.has(userId, Tier)` | 402, `false` |
| Is the player shown that Plus exists | `membership.Memberships.isShownTo(userId)` | `false` |

402 is a problem document with the code `membership_required`.

**Supporter avatars are already held to this.** `PATCH /api/v1/me` refuses an `avatar` that starts with
`supporter-` (`SupporterAvatars.PREFIX`) to somebody without Plus. A new one needs a drawing in the app and
nothing in the backend. A free or an earned avatar must never have a name that starts so. Because `identity`
cannot depend on `membership`, it declares the interface and `membership` implements it.

**Card styles have the check and nothing that uses it yet.** Keeping the style a player chose, and the
endpoint for it, belong to the looks. What chooses a style calls `require` first; what reads one
passes it through `allows`; going back to the card of the rank asks nothing. No other class names a tier
for card styles.

**When Plus ends:** an avatar that is worn stays on, and can be put on again in place of a photo, until the
player chooses another. After that it is refused. A card style rests: keep the row, and `allows` brings it back
with Plus.

## In the app

From `mobile/src/membership`:

| To know | Use |
|---|---|
| The player's membership | `useMembership()` in `api.ts`: `shown`, `active`, `tier`, `until` |
| Whether a look can be chosen or is locked | `mayChoose(membership.data, 'supporterAvatars')`, or `'cardStyles'` |
| Whether a tier's things are the player's | `includes(membership, tier)` |

- Show nothing of Plus unless `membership.data?.shown`.
- Locked looks can be seen, with a button to `/plus`. Nothing pops up.
- Still handle a refusal: Plus can end while the screen is open.
- A look that is built is switched on in `TIERS` in `plus.ts`: `ready: true`, and `href` to its screen. That
  takes `Coming` off the Plus screen. Nothing else there has to change.

## Trying it

An admin gives any tier under `Find a player` (`PUT /api/v1/admin/memberships/{userId}`). In the user test
`member` has Plus and `lapsed` had it until two days ago ([user-test.md](user-test.md), K).
`LookEntitlementTests` goes through every tier, and shows how a test gives one and ends it.
