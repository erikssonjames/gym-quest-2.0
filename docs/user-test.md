# The user test

Every flow a player, a reviewer and an admin can take through HeroWeight, written down to be walked
through by hand. Each flow says who to sign in as, what to do, and what must be seen. Whatever
differs goes into [user-test-findings.md](user-test-findings.md), also when it is only ugly or
confusing. Fixing it is separate work.

Why the players are made the way they are: [decision 38](decisions/0038-prepared-players-are-played-through-the-api.md).

## Before a sitting

Docker has to be running. From the repository's root:

```
docker compose up -d
cd backend && ./gradlew preparePlayers                  # a minute and a half
cd .. && docker compose --profile user-test up -d --build
```

Then start the app against that backend: the `mobile-web-user-test` launch configuration, or in
PowerShell, from `mobile/`: `$env:EXPO_PUBLIC_API_URL="http://localhost:8090"; pnpm exec expo start --web --port 8084`.
Open <http://localhost:8084>, at the width of a phone.

- **Prepare again before every sitting, on the day itself.** A rank is reached once, and today's
  quests are tomorrow's. Preparing replaces everything the last sitting did; the backend can keep
  running, but sign out in the app first. It does not work in the first hour after midnight, here
  or in UTC.
- **Everybody's email address** is their name with `@quest.test`. They share one
  password, which the command prints: three words with spaces between them. It is also `PASSWORD` in
  `backend/src/test/java/com/heroweight/support/TestApi.java`.
- **`rookie` gets a password of its own** in A5 and another in A7. From then on sign in as `rookie`
  with the one you chose last, and as everybody else with the printed one. Preparing again puts
  the printed one back.
- **It is a database of its own** (`heroweight_user_test`). The accounts of everyday development
  are not touched, and production is never involved.
- **Emails** arrive in Mailpit, <http://localhost:8025>.
- **A video to hand in:** `backend/src/test/resources/usertest/proof.mp4`.
- **On a phone** in the same network: set `USER_TEST_HOST` to this computer's address before
  starting the backend, so that videos can be reached, and start the app with
  `EXPO_PUBLIC_API_URL=http://<that address>:8090`. Not tried yet.

Flows in one area are written to be walked in order. The order matters where a player is used
twice; a flow says so. `Sign in as` means: sign out (Profile, Settings, Account) and sign in.

Up to four sets can be tapped in quickly. Five or more sets logged within seconds of each other
count as typed in afterwards and pay half, which is a flow of its own (D5).

## The prepared players

| Player | State when a sitting starts | Flows |
|---|---|---|
| `boss` | The admin. The review queue holds at least two of each kind | I |
| `nils`, `oskar`, `viktor` | On the bench press and squat boards in Open. `nils` and `freja` follow each other | G, H, I |
| `freja`, `maja`, `elin` | The same in Women | G, H, I |
| `veteran` | Five months of training: a long history, a streak, badges, records, two plans, body weight told | B, C, G, K |
| `popular` | Public, with six followers and posts. One post has more than fifty comments | H |
| `rookie` | Has never trained | B, C |
| `almost` | One set of eight reps short of today's first quest | F1 |
| `claimant` | A quest of today, one of yesterday and a journey step to claim | F2 |
| `levelup` | A few sets short of level 8 | D1 |
| `rankup` | A few sets short of the rank Iron | D2 |
| `maxedout` | At today's limit on workout XP | D4 |
| `streaker` | A streak of five weeks, not yet kept this week | F4 |
| `tiershort` | One session short of a badge's second tier | F3 |
| `heavy` | Benches 60 kg for 8 reps, nothing held | E1 |
| `distrusted` | Trust below 30 | E2 |
| `waiting` | The XP of two sessions is held | E3 |
| `reversed` | The XP of one session was taken back, no appeal yet | E4 |
| `excluded` | Left out of leaderboards, no appeal yet | E5, G6 |
| `banned` | Banned, no appeal yet | E6 |
| `spent` | Banned, and the appeal was refused | E7 |
| `pleading` | Two appeals wait for an answer | I4 |
| `benchstar` | The best bench of all, with no video handed in | G4 |
| `filmer` | Four videos wait for a reviewer | F5, I3 |
| `retaker` | Two videos were turned down | F6, G5 |
| `hermit` | Private, one follower, two requests to answer | H3 |
| `notified` | Private, with an unread notification of every kind | H9 |
| `nameless` | Has not picked a username | A3 |
| `unasked` | From before the age and the terms were asked about | A10 |
| `outdated` | Agreed to terms that have changed since | A11 |
| `leaving` | Asked for the account to be deleted three days ago | A9 |
| `member` | Has Plus, the middle tier, for another month, and four months of training, with a report of every week | K2, K5 to K8 |
| `lapsed` | Had HeroWeight Plus until two days ago, and has used the three free tries of the AI | K3 to K8 |
| `starter` | Trained for the first time last week, and once this week | K8 |
| `plus` | A year of Plus, 13 workouts, Inferno portrait and Molten level card equipped | K9 |

`newcomer@quest.test` has no account: it is for signing up.

## A. Account

**A1. Sign up.** Signed out, `Create an account`.
1. Press `Email me a code` with everything empty. *Each field says what it misses.*
2. Fill in `newcomer@quest.test`, a password and a date of birth that makes you 15, and agree.
   *Refused, with the youngest age. No email arrives.*
3. Open the terms and the privacy policy from the line you agree to. *Both open and can be read.*
4. Correct the date and ask for the code. *`Check your email`, with the address.*
5. Type a wrong code. *The code is refused, and you can try again.*
6. `Send a new code`, then type the first one. *It no longer works.* Type the new one.
   *`Pick your name`.*

**A2. An expired code.** Only when you have half an hour: ask for a code and use it 30 minutes
later. *`That code is wrong or has expired. Ask for a new one.`*

**A3. Pick a name.** As `nameless`, or straight on from A1.
1. Try a username of two letters, one with a space, and `nils`. *Each is refused with the reason,
   the last as taken.*
2. Try a word from `backend/src/main/resources/wording`. *Refused.*
3. Pick a good one and a display name. *The Train tab opens.*

**A4. A wrong password.** *The sign-in screen says the version at the bottom, the same as Settings, About.* Sign in as `rookie` with a wrong password. *`Wrong email or password.`,
and the same for an address without an account.* After ten wrong ones in a row sign-in is locked
for 15 minutes: try it on `outdated` only after A11.

**A5. Forgot the password.** Signed out, `Forgot your password?`, as `rookie`.
1. Ask for a code for an address without an account. *The same answer as for one with.*
2. Use the code from the email and set a new password. *`Password changed`; the old one no longer
   works, the new one does.* Remember it: `rookie` is used again in A6 to A8, B, C and H.

**A6. The profile.** As `rookie`, Profile, Settings, `Account`. Change the username and the display name.
*`Saved`, and Profile shows them.* Sign in uses the email, so the player is still found.

**A6b. Picture and avatar.** As `rookie`, Profile, `Customize profile`.
1. Choose an avatar. *It shows at the top at once, and on Profile.*
2. Choose a photo that is not square. *The middle of it, round, on Profile, the feed and the boards.*
3. Take the photo down. *The avatar is back.* Try a file that is no picture. *Refused, with the reason.*

**A7. Change the password.** The same screen, `Change`. A wrong current password, then the right
one. *The wrong one is refused. Afterwards you are still signed in here and nowhere else.*

**A8. Devices.** Sign in as `rookie` in a private window as well. On the first window, `Devices`.
*Two, one of them `This device`.* Sign the other one out. *It is sent to the sign-in screen at its
next request.*

**A9. Delete the account and come back.**
1. Sign in as `leaving`. *The Train tab with `Welcome back`: signing in cancelled the deletion.*
2. Account, `Delete account`, and confirm. *Signed out. The email says the date.*
3. Sign in again. *`Welcome back` again, and the sessions are still there.*

**A10. An older account is asked.** Sign in as `unasked`. *`Before you go on`, and no other screen
can be reached.*
1. Give a date that makes you 15. *Refused, with an offer to delete the account. Do not take it.*
2. Give a good date and agree. *The Train tab.*

**A11. The terms changed.** Sign in as `outdated`. *`The terms have changed`, without a date of
birth.* Continue without agreeing, then agree.

**A12. Your data.** As `veteran`, Profile, Settings, `Your data`.
1. Open the privacy policy, the terms and `Deleting your account`. *Each opens.*
2. `Download your data`. *One file, with the sessions, XP and the body weight in it.*
3. `Write to us`. *The email program, or a hint where to write.*
4. Change the body weight, then remove it. *Saved; Personal records follow, see G2.*

## B. The shell

**B1. Every tab**, as `veteran` and then as `rookie`: Train, Workouts, Feed, Profile.
*With `rookie` every list says what will be there, and nothing looks broken or still loading. The name
of each tab is one thin line at the top, level with its icons, and stays there while the tab scrolls.*

**B1b. What is unread.** As `excluded`, look at the tab bar. *A number on Train for the rewards to
claim and on Feed for the notifications, and a dot on Profile for the account standing.* Open
Profile. *The decision is at the top, marked, and the gear has a dot too.* Read it and come back. *The dot and the marks are
gone, also after a reload.* Claim rewards until a level is reached. *A dot on Profile, until it is
opened.* As somebody who follows a player who has posted since: *a dot on Feed.*

**B1c. The iPhone's own tab bar.** Only on an iPhone, with iOS 26 for the glass. Repeat B1 and B1b,
in both themes. *The bar is glass and what scrolls shows through it. The numbers and the dots are the
system's red badges. The end of every tab can be scrolled clear of the bar, and the top of a tab does
not stand lower than the top of a screen without the bar.* Scroll down and tap the open tab. *It goes
back to the top.*

**B2. Both themes.** Switch the system between light and dark and look at every tab, a session, a
post, a quest and the moments of D and F. *Everything can be read in both.*

**B3. Reduced motion.** Switch it on in the system and repeat D1. *The moment shows without
movement.*

**B4. Without a connection.** As `veteran`, with the app open: switch the network off (developer
tools, Network, Offline) and go through the tabs. *What was seen before is still there. What
needs the backend says so, with a way to try again.*

**B5. Too old a version.** Start the backend once with `USER_TEST_MIN_APP_VERSION=9.0.0`.
*`Update HeroWeight`, and nothing else can be reached.* Start it again without.

## C. Training

**C1. The catalog.** As `rookie`, Workouts, `New workout`, `Add exercise`. Search for `press`, and
for nonsense. *Results as you type; nonsense says nothing was found.*

**C2. Make and change a plan.** As `rookie`.
1. Save without a name, then without an exercise. *Told what is missing.*
2. Name it, add three exercises, change sets, reps and the order, save. *It is listed on Workouts.*
3. Open it, `Edit workout`, move one, remove one, save. *The plan shows it.*
4. Make a second one and delete it.

In a session every set is a row with a tick. A row that is not ticked is not logged.

**C3. A session from a plan.** Open the plan, `Start workout`. *The exercises are there with a row
for every planned set, and the first one stands out.*
1. Tick one weighted set, one bodyweight set and one hold (add `Plank`). *The row fills, the bar at
   the top grows, and the next set stands out.*
2. Change the reps of a ticked set, then take a tick away and put it back. *The numbers stay.*
3. `…` on an exercise, `Remove last set`. *Asked first only when that set is ticked.*
4. Leave with `Back`. *Train shows `Continue workout`, and the session is as it was.*
5. `Finish` with sets left. *Says how many are not ticked.* Finish. *Only the ticked ones are on the
   session, and the earned XP.*

**C3b. The last time.** Start the same plan again. *Every exercise that was done says `Last time` with
its best set, and the rows hold what each set was.* Type a heavier weight into the first row. *The
rows after it that had the same weight follow, and once it is ticked the line says by how much it
is over the last time.* Tick all of it, then a set of the next exercise. *The first one folds up.*

**C4. Bounds.** In a session, try to tick a bench press of 900 kg, 0 reps, and letters. *Refused
under the row, with the most it can be.*

**C5. Discard.** Start a freestyle session, log a set, `Discard workout`. *Asked first; afterwards
it is in no list.*

**C6. Without a connection.** As `rookie`, switch the network off.
1. Make a plan and save it. *On Workouts, marked `Not synced`.*
2. Start a session, log three sets, finish. *`Saved on this phone`, with no XP yet.*
3. Go to another tab and switch the network on. *Both marks go away, and the earned moment plays.*

**C7. History.** As `veteran`, Train, `All sessions`, and `Show older sessions` to the end. *No
session twice and none missing between two pages; the oldest is five months old.*

**C8. A session's screen, and deleting it.** Open the latest one of `veteran`. *Sets, kilograms,
time, XP.* `Delete session`. *The question names the XP that goes; afterwards the total is that
much lower.*

## D. Progression

Open Profile once after signing in, before training. A moment plays when the phone sees a
number change, so it has to have seen the old one. Do not claim a quest first: its XP is enough
to reach the level.

**D1. A level.** As `levelup`: four sets of ten push-ups, finish. *The XP counts up, then the level
moment, once. Going back and forth does not bring it again.*

**D2. A rank.** As `rankup`, the same. *`Iron reached`, with its emblem.* Profile, then the rank.
*`Ranks` lists them all, with yours marked and
the ones ahead of you grey. The level card on Train and Profile has the look of the new rank.*

**D3. Skills.** Still `rankup`, Profile. *Push has grown by the push-ups, the other three have
not.*

**D4. The day's limit.** As `maxedout`, three sets. *No XP, and the session says the day's limit is
why.*

**D5. Typed in afterwards.** As `elin`, tick six sets of ten push-ups as fast as you can. *From the fifth on, the
screen says to tick each set as you do it.* Finish.
*Half the XP, and the session says why.*

## E. Integrity and standing

**E1. A session is held.** As `heavy`, four sets of bench press, 120 kg for 8. *The session says its
XP is held, and Profile shows the held amount on its own line, at the top of `Progress`. The level has not moved.*
Afterwards decide it in I2 and come back. *Paid, with a notification.*

**E2. Trust counts.** As `distrusted`, three sets of 85 kg for 8. *Held.* Others are paid for the
same jump.

**E3. Held for a while.** As `waiting`, Profile. *600 XP held.* Open both sessions from Train.

**E4. XP taken back.** As `reversed`, Profile, Settings, `Account standing`. *What happened, why, and the
session it is about.* Send an empty appeal, then a real one. *The empty one is refused; the real
one shows as waiting and cannot be sent twice.*

**E5. Left out of leaderboards.** As `excluded`, `Account standing`, the same way. See also G6.

**E6. Banned.** Sign in as `banned`. *Why, and an appeal, and no way into the app.* Appeal, then
`Check again`.

**E7. The appeal is used up.** Sign in as `spent`. *The reviewer's answer, and no field to appeal.*

## F. Quests and badges

**F1. Finish today's quest.** As `almost`, Train. Log one set of eight reps and finish. *The first
of today's quests can be claimed.* Claim it. *The XP arrives once, also when you press twice.*

**F2. Claim what waits.** As `claimant`. *Train says how many rewards wait and what they pay, and so
does the tab.* Press it.
1. Claim yesterday's, under `Still to claim`. *It leaves the list.*
2. Claim the first step of the journey. *The next step takes its place.*
3. Claim `Train today` or whatever is first today, then delete the session called `Today`. *The
   reward goes with it: the total is lower, and the quest is open again.*

**F3. A badge's tier.** As `tiershort`, open Profile, then train one set. *Back on Profile
`Frequent Lifter` reaches tier 2, with a moment that plays once at the top.*

**F4. The streak.** As `streaker`, Profile. *Five weeks, not six.* Train one set. *Six.*

**F5. A skill quest waits.** As `filmer`, `All quests`, `Skill quests`. *Two are waiting for a
reviewer, and a second video cannot be handed in.* After I3 come back. *The accepted one can be
claimed, and claiming it opens the one behind it.*

**F6. Turned down, and again.** As `retaker`, `One strict pull-up`. *The reviewer's words.* Pick the
test video and `Hand in`. *It uploads, is checked, and waits for a reviewer.*

## G. Records and leaderboards

**G1. A new record.** As `nils`, bench press 1 set of 115 kg for 1. *`New record` on the session.*

**G2. Personal records.** As `veteran`, Profile, `Personal records`. *The best of every exercise,
and the estimated one-rep max as a multiple of the body weight. Without a body weight (A12) the
multiple is gone.*

**G3. The boards.** As `maja`, `Leaderboards`, `Bench Press`. *Open lists everybody, Women the three
women.* Open a place's video. *It plays, with the board and the player behind it.* Change your
division to Open and look again. *You are off the women's board.* Change it back.

**G4. Hand in a set.** As `benchstar`, the bench press board. *Your best set, 140 kg.* Pick the test
video and hand it in. *Waiting for a reviewer, and not on the board.* Accept it as `boss`. *First
place in Open, with the video, and a post on the feed.*

**G5. Turned down.** As `retaker`, the squat board. *The reviewer's words, and a way to hand in
another.*

**G6. Left out.** As `excluded`, `Leaderboards`. *It says you are left out and where to read why. Every
board still says who leads it, opens, and plays its videos. No video can be handed in, and your
120 kg is not on the deadlift board.*

## H. Social

**H1. Find and follow.** As `rookie`, Feed, the button next to the bell: type `po`, open `popular`, follow. *The
posts are on your feed at once.* Look at the lists of followers and following. Unfollow. *The
posts are gone from the feed.*

**H2. Ask a private account.** As `rookie`, find `hermit` and follow. *`Requested`, and no posts.*

**H3. Answer requests.** As `hermit`, Feed, `Follow requests`. *Three, with the one from H2.* Accept
two and turn one down. *As those players: the accepted ones see the posts, the other does not and
is not told.*

**H4. Share a session.** As `freja`, open a session and share it. *On your feed, and on that of
`nils`.* React and comment as `nils`. *`freja` is told.* Take the post off as `freja`. *Gone for
both; the session itself stays.*

**H5. Comments.** As `popular`, the post `The long one`. *`Show earlier comments` goes back to
number 1, none twice.* Add one, remove it, and remove one of somebody else's. Try an empty one,
and one with a word from the list of A3. *Both are refused.*

**H6. React.** As `maja` on the same post: change the reaction, then take it back. *The numbers
follow.*

**H7. Report.** As `maja`, report a post, a comment and a player. *Thanked each time, and told once
when a reviewer has decided (I5).*

**H8. Block.** As `nils`, block `oskar` on their page. *Neither finds the other, and the comments
are gone for both.* Unblock under `Privacy and notifications`. *They see each other again, and
nobody follows anybody by itself.*

**H8b. A profile.** As `nils`, open `oskar` from the feed or `Find a player`, and then your own Profile tab.
*The same screen both times: the name in the top bar; the picture with followers, following and the week
streak beside it; the rank and level under it; one button; and `Progress` and `Posts` to switch between, in
the upper half of the screen.* `Progress`: *the level card, the rank, the total level, the skills,
the latest records and every badge, the held ones first.* As `rookie`, open `hermit`, the private account of H2.
*`Progress` shows everything; `Posts` says the account is private.* Back as `nils`, your own: *`Customize profile` in place of
`Follow`; above the rest of `Progress`, held XP when there is any and `Your training` (personal records, weekly
reports, the analysis with Plus, leaderboards); the rank opens the ranks; no report or block at the foot.* Four
tabs, no Progress. Feed has `Leaderboards` in its header.
The gear opens Settings. *Privacy, account, your data, Plus and the rest are there, and Back returns to Profile.*
Check both themes.

**H9. Notifications.** As `notified`, the bell on Feed. *Ten, one of every kind, and the number
goes away.* Press each one. *It opens what it is about.* `Your week of …` opens the report of last week.

**H10. Privacy and notifications.** As `notified`.
1. Make the account public. *Follows no longer ask.* What waits: answer it.
2. Switch `Post my milestones` off and set a record. *No post.* Switch it on. *The record is not
   posted later.*
3. Switch a kind of push off. *Remembered after signing in again.* Pushes themselves cannot be
   tested yet.

## I. Reviewing, as `boss`

**I1. The queue.** Profile, Settings, `Review queue`. *Eleven to begin with, the oldest first, at least two
of every kind.*

**I2. Held XP.** The two of `waiting`: pay one, turn the other down. *As `waiting`: one paid and one
not, each session says which, and nothing is held any more.*

**I3. Videos.** The four of `filmer`: watch each, accept one quest and one board, and turn down the
other two with a word for the player. *As `filmer`: both answers, and a place on the board.*

**I4. Appeals.** The two of `pleading`: grant one, refuse one. *As `pleading`: the XP of one is back,
and the answer to the other can be read.*

**I5. Reports.** Uphold the one about the comment, dismiss the one about the post. *The comment is
gone, the post is not, and `popular` and `elin` are told.* The one about `oskar` takes an action
of yours: I7.

**I6. Looking back.** `Decided reviews`. *Everything you just decided, with who and what was
written.*

**I7. Sanctions.** `Find a player`, `oskar`: trust, sanctions, sessions.
1. Take back the XP of a session. *As `oskar`: told, with the reason.*
2. Leave them out of leaderboards. *Off both boards.*
3. Ban them. *As `oskar`: the screen of E6, within a few minutes where they were signed in.*
4. Lift all three. *Everything is back, the places on the boards too.*

**I7b. Take a picture down.** Give `maja` a photo (A6b), then `Find a player`, `maja`, `Take the
picture down`. *Asked first. As `maja`: told, and shown by an avatar.*

**I8. Delete an account.** Last of all. `viktor` with `Delete in 30 days`, and `elin` with
`Erase now`. *An email to `viktor`; both are signed out and cannot be found.* Sign in as
`viktor`. *`Welcome back`.*

**I9. Operations.** Profile, Settings, `Operations`. *Everything in order.* `Run the checks now`. *Still in
order, after everything above.* Anything else is a finding, and the most serious kind.

## J. When something breaks

**J1. The crash screen.** Profile, Settings, `Crash trial` (development builds only), `Fail to draw`.
*`Something went wrong`, and `Try again` brings the app back.*

**J2. The backend is gone.** `docker compose stop user-test-backend`, then use the app. *Every screen
says it cannot reach HeroWeight. Nothing that was logged is lost.* Start it again with
`docker compose --profile user-test up -d`.

## K. HeroWeight Plus

It is shown to everybody here, and in production to nobody yet but those who were given it.

**K1. What it is.** As `veteran`, Profile, Settings, `HeroWeight Plus`. *You do not have it, and it cannot be bought
yet. `Free` and `Plus` are listed with what is in each, and what is never sold.
Nothing says Plus Lite or Plus Max.*

**K2. With Plus.** As `member`, Profile, Settings. *The row says until when. The screen says `You have Plus` and
the same day, and marks Plus as `Yours`. `Charts of all time` there opens the personal records,
`Training analysis` the analysis, and `Supporter avatars` and `Level card styles` open `Customize profile`.*

**K3. Plus that ended.** As `lapsed`, Profile, Settings. *The row and the screen say when it ended.*

**K4. Giving it.** As `boss`, `Find a player`, `lapsed`, `HeroWeight Plus`.
1. Choose `Plus Lite` and `Give 30 days`. *`Has Plus Lite`, until thirty days from now.* Again. *Sixty.*
2. Sign in as `lapsed`. *The row in Settings says `HeroWeight Plus Lite` and the same day. `Training analysis` on
   Profile opens, and `Build with AI` still has no tries. The Plus screen lists `Plus Lite` as `Yours`, and `Plus`.*
3. As `boss`, choose `Plus Max` and `Give 30 days`. *`Has Plus Max`.* As `lapsed`, `Build with AI`. *Thirty left.* The Plus
   screen. *`Plus Max` as `Yours`, in place of `Plus`.*
4. As `boss`, `End it now`. *`Does not have Plus`, ended today.*

**K5. Charts of an exercise.**
1. As `veteran`, who never had Plus, Profile, `Personal records`, `Charts and sessions` under `Bench Press`.
   *A chart each of the heaviest set, the estimated one-rep max, the average working weight and the volume. A
   line says which day they start on, 90 days with today.* `Show all` under `Sessions`. *Five months of them, and the
   oldest opens.*
2. Touch a chart and move along it. *The amount, the day and the change above it follow the finger.* `Open this
   session`. *It is the one of that day.* Scroll the screen with a finger that starts on a chart. *It scrolls.*
3. As `member`, the same way. *The charts go back four months.* Change between `90 days`, `1 year` and `All time`.
   *They follow.*
4. Open the newest session, delete it and go back. *It is gone from the charts and the list.*
5. `Charts and sessions` under `Plank`, and under `Pull-Up`. *One chart of the hold, one of the reps.*
6. As `lapsed`. *The charts of the last 90 days, like for anybody without Plus.*

**K6. A workout built with AI.** Here a stand-in answers instead of the AI, and says so. Start the backend
with `ANTHROPIC_API_KEY` set to try the real one.
1. As `veteran`, Workouts, `Build with AI`. *It says what is sent, to whom, and what never is, and asks before
   anything else.* `Build workout` is not there until the box is ticked and `Agree` pressed.
2. Choose a goal, a time and only `Dumbbell`, and `Build workout`. *`3 free tries` became two. It says that it
   is working, then shows the workout with why, marked as made by AI.* Every exercise uses dumbbells or nothing.
3. `Ask for a change`, write `shorter`, build. *Another version.*
4. `Edit and save`, change something, `Save workout`. *It is among your workouts, like any other.*
5. Build one and leave the screen while it works. Come back. *It is there.*
6. Write `no answer` as the wish, and then `decline`. *The first says to try again, the second to say it in
   another way. Neither costs a try.*
7. Profile, Settings, `Your data`, `Workouts built with AI`, `Take it back`. *`Build with AI` asks again, and the last
   workout is gone.*
8. As `lapsed`, `Build with AI`. *No tries left, and the way to HeroWeight Plus.* As `member`. *Fifteen.*

**K7. Training analysis.** As `member`, Profile, `Training analysis`.
1. *The last 30 days next to the 30 before them, with the dates in words. Every number has what it was and the
   change.* Choose `Week`, `90 days`, `Year`. *Everything follows. The year says when your first session was,
   and has no share of what was nothing.*
2. `Other days`. Pick a first and a last day, then `Other days` to compare with. *The days in words are the ones
   you picked. No day after today can be picked, and the last is never before the first.*
3. Touch a day with training. *Its session is under the calendar, and opens.*
4. Touch the chest, the thighs and the back. *The muscle has a ring. Under the body: its direct and indirect sets,
   apart, what they were before, and the exercises.* `See every set`. *As many direct sets as it said.*
5. Go through `Every muscle`. *The same numbers, without the picture.*
6. An exercise at the bottom, `Bench Press`. *Its numbers, which way it is going and from how many sessions, how many
   times your body weight, and every record with the day.* Then `Dip`. *`No new best in` so many sessions.*
7. Open the newest session from the calendar, delete it and go back. *One session fewer, and its sets are gone
   from the muscles.* Profile. *No level changed for looking; the deleted session's XP went with it.*
8. `How it is counted`. *It explains every number on the screen, and what it does not say.*
9. As `lapsed`, the same way. *`Part of HeroWeight Plus`, and the way to it.*

**K8. Weekly reports.** Reports are written on Monday morning for the week before; a week without a
session has none.
1. As `starter`, Profile, `Weekly reports`. *One report, of last week, and when the next one comes.* Open it.
   *Three sessions, the time, the sets, the XP and the level. It says this is the first week and from which Monday
   on it is compared with the weeks before. Nothing praises and nothing scolds.* Each session opens.
2. As `member`, the same way. *A report of every week trained, the latest first.* Open the newest.
   *Next to last week and to the average of four weeks, the strongest improvements, the muscles in direct and
   indirect sets, the days trained in each of eight weeks, an exercise without a new best, and what is closest:
   a level, a skill, a badge tier.* Every improvement and plateau opens its session, and a muscle its sets.
3. `Share`. Tick two of the numbers off. *The picture has only what is ticked, and no name of a muscle or an
   exercise you did not choose.* Share it (on a computer it downloads).
4. Delete a session of last week, go back and wait a minute. *The report has one session fewer; a report of a week
   whose only session was deleted is gone from the list.*
5. As `lapsed`, open the newest report. *What the week came to, and in place of the comparisons, that they are a
   part of HeroWeight Plus and the way to it.*
6. As `notified`, `Privacy and notifications`. *`Weekly reports` can be switched off like the rest.*

**K9. Premium looks.** Sign in as `plus@quest.test` with the printed password. Open Progress
to see the Molten level card, then Profile → Customize profile to see the framed Inferno portrait.
Preview a different card and close it. *Molten stays equipped.* Equip a different style, sign out
and sign back in. *The new style persists.* This player is independent of the other Plus flows.

## What no flow reaches

- **`Gallery` and `Video upload trial`** are for developers and not in a real build. Every other
  screen is in a flow above.
- **Push notifications, and the buttons for Google and Apple,** do not exist yet: they need
  accounts with both companies.
- **Videos in the real bucket.** Production has none yet. Here they go to a stand-in.
- **Emails in a real inbox.** Mailpit catches them.
- **A phone.** Whatever is only seen there (the camera, the share sheet, vibration, the keyboard
  over a field, the app in the background) waits for a development build ([beta.md](beta.md)).
