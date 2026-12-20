# Player looks

From Profile, open Customize profile. Tap a portrait or card to inspect it with your own level,
rank and XP. Close discards the preview. Equip saves it. To share a PNG, open the equipped card.
The preview includes your username and your current picture. Changing only a card keeps your photo.

## Unlocks and rendering

The twelve original animals still define the default avatar hash. The twelve Plus portraits use
the existing membership tiers. Lite includes portraits, and Plus and Max also include card styles.
The gallery respects the backend's membership visibility switch. Classic retains earned rank art.
Tide and Dusk are always available.

| Portrait | Overall level |
| --- | ---: |
| Ironheart | 5 |
| Trailblazer | 10 |
| Champion | 20 |
| Sentinel | 30 |
| Vanguard | 50 |
| Summit | 75 |

The identity module owns the selection and free fallback fields on app_user. PATCH /api/v1/me
accepts avatar and cardStyle independently. The cosmetics module implements AppearancePolicy
and checks the wearer's current rights on writes and face reads. Lists batch the tier and level
lookups. When rights lapse the next read shows the last standard choices, or defaults. Restoring
rights restores the old look unless a new one was equipped. Cached offline faces refresh on sync.

The illustrated heads are bundled 512px WebP assets. Use a portrait with a central face and
enough contrast at 32px. Each premium portrait includes a gold and enamel frame keyed to its light colour.
The frame is decorative and has no separate entitlement. Premium cards use bundled WebP
landscapes beneath the SVG foil edge and text scrim. Standard cards keep their vector art. The rank emblem and XP
always come from progression. Thumbnails are static. Premium portraits animate on profile pages, in previews and during celebrations.
The artwork stays still under SVG lighting and moving particles. The 200-unit paths in
mobile/src/cosmetics/portrait-effects.ts follow the original crop of each illustration.
Reduced motion, low power mode, screen blur and a backgrounded app pause the effects.
Both portrait and card effects are omitted from PNG exports. Rebuild native clients to include expo-battery.

## Release checks on real devices

- Compare free and Plus portraits without names, badges or motion at 32px and profile size in both
  themes. Record identification and preference separately against the targets in [phase 2](plus-roadmap.md).
- Test a long name, large text, reduced motion and a busy feed on a lower-end phone. Inspect
  clipped edges, scrolling, contrast and whether the equipped rank is always clear.
- Preview without saving, switch from a photo, change just the card, and inspect from another
  account. Check the feed, comments, leaderboard, profile, record and level celebrations.
- Export the equipped card on iOS, Android and web. Compare the PNG with its preview, including
  the photo. Revoke Plus, refresh both accounts, then regrant and confirm restoration.

## Animated card landscapes

The full-size premium cards render SVG lighting and weather over the illustration and behind
the text. Obsidian lights the eclipse, Supernova sends a meteor across the sky, Molten lifts
embers through the lava, and Aurora moves curtains of light. Holographic refracts a sweeping
highlight, Cyberpunk adds neon rain, Frozen catches the light through snow, and Ancient has
shafts of sunlight and drifting dust. Each scene uses one clock. The gallery and Plus thumbnail
rows stay static. Check the full preview with motion enabled and disabled.
