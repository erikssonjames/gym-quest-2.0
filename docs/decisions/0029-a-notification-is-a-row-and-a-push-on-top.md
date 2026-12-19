# 29. A notification is a row in a list, and a push on top of it

The roadmap asked section 9 for push. Sections 6, 7 and 8 had each left something for it: nothing
told a player that a reviewer had decided, that a sanction was imposed or lifted, or that a badge
tier was reached. The project has no EAS project, no APNs or FCM key, and has not run on a phone.

**Decision.**

- **A notification is a row first** (`notification`): who is told, a sentence, and where a tap
  leads. The list of these is what the app shows, and it is the record.
- **A push is the same sentence sent to the phone on top,** when the player wants pushes of that
  group. Nothing depends on it arriving.
- **`notifications` is a module nothing depends on.** It listens: to social (somebody followed,
  asked to follow, accepted a request, reacted, commented), to quests (a badge's tier), and to
  moderation (a review decided, a sanction imposed or lifted).
- **A player is told of one thing once.** Every notification names what it is about, and the list
  keeps one per name, so an event heard twice, or a reaction taken back and made again, tells
  once.
- **Nobody is told about what they did themselves,** and a report that was decided is not told to
  the player it was about. Since step 12.1 it is told to whoever made it (`social.ReportAnswered`),
  and a player whose post or comment a reviewer removed over it is told that it is gone
  (`social.ContentRemoved`), with what it said and not who reported it.
- **Five groups can be switched off for the phone:** followers, reactions, comments, badges,
  reviews. A group that is off is still listed in the app.
- **Pushes go through Expo's push service,** which hands them to Apple and Google. A phone
  registers the token Expo gave it under a name it gives itself once.
- **A phone gets a push only while the session it registered with is signed in.**
  `identity.SignedInDevices` is asked before every send.
- **A push is sent once the notification is stored, off the thread that stored it, and not
  retried.** Expo's answer is kept as a ticket; a job asks for the receipts a quarter of an hour
  later and forgets a phone that Expo says is no longer registered.
- **Push is switched off until there is something to push to** (`PUSH_ENABLED`). Everything else
  works without it.

**Why.**

*A list, because a push is not a place to keep anything.* A push can be switched off in the
phone's settings, swallowed by a focus mode, or sent to a phone that was reset last week. A
reviewer's decision about somebody's XP has to be readable whether or not the phone showed it.
The row is written in the same transaction that hears the event; the push is a courtesy on top.

*That is also why a failed push is not tried again.* A retry needs a queue, an attempt count and
a give-up rule, to deliver a sentence the player will find in the app anyway. If pushes turn out
to matter more than that, the ticket table is where an attempt count goes.

*Expo, and not Apple and Google directly.* The app is built with EAS, which holds the push
credentials already, and Expo's service is one HTTP call for both platforms. Talking to APNs and
FCM directly is two protocols and two sets of keys to rotate, to save a hop. The price is that
the text of a notification passes through Expo's servers; it is a sentence such as "sam follows
you", and never an email address or a token.

*The auth session with the phone.* A push goes to a device, not to a request with a token. A
phone that was signed out from another device, or whose sign-in ran out, must not go on showing
"sam commented" on its lock screen. The session is the one thing that says whether a phone is
still its player's, so the row keeps it and identity is asked.

*Its own module, at the end of every chain.* Notifications know the words for things that happen
in four modules. If any of them called it, every one of them would depend on it. Listening keeps
it a leaf: it can be changed, or switched off, without anything else noticing.

*Built now, though it cannot be run now.* The list, the settings, the registration and the
delivery are tested against a sender that records, the way email is tested without a mail
server ([decision 10](0010-email-codes-over-smtp.md)). What is left for the first phone build is
the part that only a phone can show: the permission prompt, the token, and a banner.

**Consequence.**

- Nothing has been pushed to a real phone. `ExpoPushSender` follows Expo's documentation and is
  untested against Expo. The first build with an EAS project id, credentials from `eas
  credentials`, and `PUSH_ENABLED=true` on the backend is the test.
- The app asks for permission to notify when a signed-in player first opens it, not at a moment
  that explains why. That is the first thing to look at on a phone.
- In the browser there is no push. The app there keeps the count of unread notifications up to
  date once a minute.
- A notification names its player at the time ("sam follows you"). A username that changes later
  is not followed.
- A notification stays when what it was about goes: an unfollow, a removed comment.
- A banned account is pushed "your account has been banned" and reads the rest in the app's one
  screen for banned accounts. It cannot open the list.
- An appeal that is granted tells the player once, as the sanction being lifted.
- A level-up is not a notification. The app shows it itself the next time it is opened
  ([decision 16](0016-skills-levels-and-the-first-numbers.md)).
- There is no email for any of this.
- A phone that never signs out and is never opened again stays registered until Expo reports it
  gone. A player has ten at most; the ones heard from last stay.
