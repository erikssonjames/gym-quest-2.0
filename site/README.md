# The landing page

What <https://heroweight.jameseriksson.com> shows: an ad for the app. Plain HTML, CSS and one small
script, built by a script without packages and served by nginx. Why it is made this way:
[decision 44](../docs/decisions/0044-the-landing-page-is-static-and-keeps-nothing.md).

```
node site/build.mjs                                   # writes site/dist
docker build -f site/Dockerfile -t heroweight-site .    # from the root of the repository
docker run --rm -p 8095:8080 heroweight-site            # http://localhost:8095
node site/ads/render.mjs                              # after a build: draws the ads and the link preview
```

| What | Where |
|---|---|
| The words | `src/index.html`. They say what [store-listing.md](../docs/store-listing.md) says: change both |
| The look | `src/style.css`. The colours are the app's tokens, copied from `mobile/src/global.css` |
| The card that climbs | `src/climb.js`. A section's `data-level` is the level reached there |
| The ranks, their levels and materials | nowhere here: read from the app's art and the progression rules |
| Pictures of the app | `public/img/*.webp`, 780 by 1688 |
| The ads | `ads/render.mjs` and `ads/ad.css`; the images are `ads/out/*.png` |
| The App Store pictures | `app-store/render.mjs` and `app-store/shots.css`; the images are in `app-store/out`, a folder for each display |
| The preview of a shared link | `public/img/og.png`, drawn with the ads |

## The day the app is in the App Store

Put the listing's address in `appStoreUrl` in `site.config.json`. "Coming to iPhone" turns into a
button. Then change the two places that still say "coming": the `description` at the top of
`src/index.html`, and the ads in `ads/render.mjs`, which have to be drawn again.

## Taking the pictures again

They are the prepared players of the user test (`veteran`, `nils`, `popular`) in the browser
version of the app, 390 by 844 at three times the pixels, in the light theme. Replace them with
screenshots from a phone once there is a build. The "+900 XP" card is drawn by the page, with what
the session in the picture paid.

## The App Store pictures

```
node site/build.mjs && node site/app-store/render.mjs   # draws site/app-store/out
```

The app in them is `app-store/screens/*.png`. To take one again on an iPhone with a 6.9-inch screen, in the
light theme, save the screenshot (1320 by 2868) under the same name and draw them again. A picture
from the browser is 186 pixels shorter (440 by 894 at three times the pixels) and gets a status bar drawn above
it. What is on them: `train` after a session with quests to claim, `session` half done, `earned` while the
moment plays, `profile`, `quests`, `board` (bench press), `record` (its charts) and `feed`.

## The font

Headlines are set in [Archivo](https://github.com/Omnibus-Type/Archivo), under the SIL Open Font
License (`public/fonts/LICENSE.txt`). It is served from here, so that a visit reaches nobody else.
