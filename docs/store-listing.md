# Store listings

What goes into App Store Connect and the Google Play Console for HeroWeight: the words, the
answers to the stores' questionnaires, and what a reviewer is told. Nothing here has been
submitted yet. The answers describe the app as it is; when what the app keeps or does changes,
change the privacy policy (`backend/src/main/resources/legal/privacy.html`) and this page
together.

Ids: bundle id and Android package `com.jameseriksson.heroweight` (`mobile/app.json`).

## Addresses the stores ask for

| What | Address |
|---|---|
| Privacy policy | `https://heroweight-api.jameseriksson.com/legal/privacy` |
| Terms of use (Apple: the licence agreement field) | `https://heroweight-api.jameseriksson.com/legal/terms` |
| Support | `https://heroweight-api.jameseriksson.com/legal/support` |
| Account deletion (Google Play, Data safety) | `https://heroweight-api.jameseriksson.com/legal/delete-account` |
| Contact email | `heroweight@jameseriksson.com` |

The marketing address is `https://heroweight.jameseriksson.com`, the landing page (`site/`). It says
what this page says: change both. Once the app is listed, put the listing's address in
`site/site.config.json`.

## The words

**Name:** HeroWeight

**Subtitle** (App Store, 30 characters): `Turn training into a quest`. The line used everywhere else, with "your" in it, is
one character too long here.

**Short description** (Google Play, 80 characters): `Log your workouts, earn XP, level up, finish quests and climb the leaderboards.`

**Promotional text** (App Store, 170 characters): `Every set you log earns XP. Level up four skills, keep your weekly streak, finish daily quests and put your best lifts on the leaderboard.`

**Keywords** (App Store, 100 characters): `workout,gym,log,tracker,strength,lifting,xp,level,quests,streak,records,leaderboard,fitness,training`

**Copyright** (App Store): the year and the owner's legal name, without the sign: `2026 James Eriksson`

**Description:**

> HeroWeight turns the training you already do into a game.
>
> LOG IT. Start a session, pick your exercises and log every set: weight and reps, bodyweight
> reps, or holds by the second. It works without a connection and catches up by itself. Plan
> workouts ahead and start one with a tap.
>
> EARN IT. Every set pays XP into one of four skills: Push, Pull, Legs and Core. Levels have no
> cap, and eleven ranks mark the way up, from the first shield to the last.
>
> QUESTS AND BADGES. Three quests a day, three a week, a journey that unfolds step by step, and
> badges that count what you do for as long as you train. Keep your streak by training every
> week.
>
> RECORDS. Your best set of every exercise, worked out for you, with the new records each
> session set.
>
> LEADERBOARDS YOU CAN TRUST. Twelve boards for the big lifts, bodyweight feats and holds, in
> Open and Women's divisions. A place on a board takes a video, and a reviewer checks every one
> against a written standard.
>
> TRAIN WITH OTHERS. Follow other players, see their milestones on your feed, react and
> comment. Keep your account private if you prefer.
>
> FAIR PLAY. Every workout is checked for whether it is plausible. Cheating does not pay.
>
> YOURS. No ads, no tracking. Download everything HeroWeight keeps about you, or delete your
> account, from the app at any time.
>
> You have to be 16 or older to use HeroWeight. HeroWeight is a game, not a coach or a doctor:
> train within your limits.

**Category:** Health & Fitness. Secondary (App Store): Sports.

**Price:** Free. No in-app purchases, no ads. This is what to submit for as long as Plus cannot be bought.

**HeroWeight Plus**, from the day it is on sale (step 14.7 of the [roadmap](roadmap.md)). The landing page
shows it already, as planned and not on sale ([decision 51](decisions/0051-only-plus-is-offered.md)):

| | Free | Plus |
|---|---|---|
| Price | €0 | €4.99 a month, €39.99 a year |
| In it | All training and the whole game, charts of the last 90 days, a report of every week trained, 3 workouts built with AI to try it | Charts of all time, training analysis (periods compared, muscles trained, where an exercise is going), each weekly report next to the weeks before, 15 workouts built with AI every 30 days, supporter avatars, level card styles |

Never for sale: XP, levels, ranks, badges, a saved streak, a place on a leaderboard.

**Availability:** the EU and EEA to begin with (the policy is written for the GDPR). Adding the
USA or the UK means reading the policy against their rules first.

## Pictures

- **Screenshots** (App Store): eight, to upload in the order of their names. `site/app-store/out/6.9-inch` is
  1320 by 2868 and `6.3-inch` 1206 by 2622; App Store Connect has a box for each display and refuses the other size. `site/app-store/render.mjs` draws them, and the words on them are in it: they say what
  this page says, so change both. The app in them was photographed in the browser with the prepared players,
  so it has the browser's font. **Take the screens again on an iPhone before submitting**
  (`site/README.md` says how): Apple wants the app as it runs on the phone (guideline 2.3.3).
- **Header and search results** (App Store, the tab of that name): `header.png`, 3840 by 1646, the ranks and no
  words, and `search-results.png`, 3840 by 2560, which people see in the search results in place of the first
  screenshots. The same script draws both, with what matters inside the parts Apple says every device shows.
  The second has a screen of the app in it, so it is drawn again with the others.
- **App preview** (the optional video): not made. It has to be recorded on an iPhone.
- **App icon:** from `pnpm brand`.
- **Feature graphic** (Google Play, 1024 by 500): the mark on `primary`, with the rank emblems
  from `pnpm art` in a row.

## Age rating

The app's own minimum is 16 ([decision 34](decisions/0034-sixteen-or-older-and-the-terms-are-agreed-to.md)).
Answer the questionnaires as follows, and take the rating they give if it is higher than
expected: the stores decide it, not this page.

| Question | Answer |
|---|---|
| Violence, sexual content, nudity, profanity, drugs, gambling, horror | None |
| Medical or treatment information | None. It is a game about training, and gives no advice |
| User-generated content | Yes: usernames, profile pictures, comments, and videos on leaderboards |
| Users can interact or exchange content | Yes: follow, react, comment. No private messages |
| Unrestricted web access | No. The app opens its own policy pages in the browser |
| Shares location | No |
| Purchases | No |
| Ads | No |

Google Play, target audience: 16 and over. Not directed at children.

## What the app does about content from its users

Both stores ask. This is the answer, and each line is something a reviewer can find
([decision 36](decisions/0036-what-players-post-is-filtered-reported-and-answered-within-a-day.md)):

- Everybody agrees to terms that forbid objectionable content, at sign-up (terms, section 4).
- Names and comments are checked against a list of words that are never allowed.
- A profile picture is everybody's to see at once. A reviewer can take it down from the
  player's page, and a reported player's review says whether there is one.
- Every post, comment and player can be reported: the flag on a post or a comment, `Report` on
  a player's page.
- Any player can be blocked from their page. Neither sees the other from then on.
- Reports are looked at within 24 hours. What breaks the terms is removed and the account can
  be banned.
- A video is only shown to other players after a reviewer has accepted it.
- Contact: Profile, Settings, Your data, `Write to us`, and the support page.

## App privacy (App Store) and Data safety (Google Play)

No data is used to track anybody, none is sold, none goes to advertisers or data brokers. All
of it is sent encrypted. A player can ask for deletion in the app and at the address above.

| Data | Collected | Linked to the person | Why | Optional |
|---|---|---|---|---|
| Email address | Yes | Yes | Account, sign-in, the emails about the account | No |
| Name (username, display name) | Yes | Yes | Shown to other players | Display name is |
| User id | Yes | Yes | App functionality | No |
| Fitness: workouts, sets, records | Yes | Yes | App functionality | No |
| Health: body weight | Yes | Yes | App functionality (lifts next to the lifter's weight) | Yes, by consent |
| Videos | Yes | Yes | Proof for a leaderboard or a skill quest; an accepted leaderboard video is public | Yes |
| Photos: the profile picture | Yes | Yes | Shown to other players | Yes |
| Other user content: comments, reactions | Yes | Yes | App functionality | Yes |
| Other user content: a request for a workout built with AI | Yes | Yes | App functionality | Yes, by consent |
| Device id: the push token | Yes | Yes | Notifications | Yes |
| Device id: a random number of the installation, sent to Expo when the app asks for an update | Yes | No | App functionality | No |
| Crash data and diagnostics | Yes | Yes (by account id) | Fixing faults | No |
| Product interaction, advertising data, location, contacts, browsing or search history, purchases, financial information, sensitive information | No | | | |

The date of birth is asked for at sign-up, checked and not stored. Apple's form asks about data
that is collected, meaning kept: answer that it is not. Google's form counts data that is
"processed ephemerally" as not collected, which is what this is.

Shared with third parties, in the stores' sense (handed to somebody for their own use): nothing.
Cloudflare, Resend, Expo and Anthropic handle data for us and are service providers.

Third-party AI (App Store guideline 5.1.2(i)): a workout built with AI sends the request and which
exercises were done lately, with how many sets, to Anthropic. The app says so and asks before the first
time, and the player takes it back under Profile, Settings, Your data. No name, id, weight or body weight is sent
([decision 48](decisions/0048-the-ai-proposes-a-workout-and-is-told-little.md)).

iOS: `ios.config.usesNonExemptEncryption` is `false` in `app.json`. The app encrypts nothing
itself; it uses HTTPS.

## Notes for the reviewer

> HeroWeight is a game played by logging strength training. To review it you need an account:
>
> Email: (a prepared account)
> Password: (its password)
>
> The account has training history, so that levels, quests, records and the feed have something
> in them.
>
> Sign-up takes a code sent by email. The date of birth asked for there is checked against the
> minimum age of 16 and is not stored.
>
> Content from users: comments on posts, usernames, profile pictures, and videos on leaderboards. Open the Feed
> tab, then a post, to see the comments. Each comment and post has a flag to report it; a
> player's page (tap a name) has Report and Block. A video is only shown after a reviewer
> accepted it. The terms forbid objectionable content (section 4) and are agreed to at sign-up.
>
> The camera and microphone are used for one thing: recording a video of a lift to hand in as
> proof. See Feed, Leaderboards, any board. The photo library is used to choose such a video,
> and to choose a profile picture: Profile, Customize profile.
>
> Account deletion: Profile, Settings, Account, Delete account.

The prepared account does not exist yet. Section 13 makes prepared players; one of them is the
reviewer's. Do not write its password into this file.

## Before the first submission

- [ ] Somebody reads the mailbox behind `heroweight@jameseriksson.com` (the stores write there,
      and so do players).
- [ ] The privacy policy and the terms have been read by a lawyer, or the risk is taken knowingly.
- [ ] The R2 bucket exists, so that handing in a video works (sections 6 to 8).
- [ ] The screens in the App Store pictures taken again on an iPhone, the feature graphic, and the reviewer's account.
- [ ] Sign in with Apple, if the Google button ships: Apple asks for it wherever another
      company's sign-in is offered. Neither button is in the app today.
- [ ] `ios.privacyManifests`, if the first iOS build is warned about an API that needs a reason.
