# 44. The landing page is static and keeps nothing

**Decision.** `gymquest.jameseriksson.com` advertises the app. It is a folder of this repository
(`site/`), built into plain files and served by an nginx of its own, next to the API in the
namespace `gymquest2`. It has no form, no cookies, no analytics, loads nothing from anybody else
and keeps no access log. Until the app is in the App Store it says "Coming to iPhone" where the
button will be. The browser app that used to be at the address (`apps/gym-quest`) is removed.

**Why.** The app is for phones, and the old address led to a sign-in for something else. There is
nothing to download yet, and the honest options were to say so or to collect email addresses. A
waitlist would need a table, an email to confirm, and its own lines in the privacy policy, for a
page few people visit yet.

It is in this repository because what it shows is the game: the rank emblems, the materials of the
level card and the levels of the ranks are read from the files the app uses, so the page cannot
show a rank the app does not have. It is an image of its own, not part of the backend, so that a
changed sentence does not restart the API.

**Consequence.** Nobody who sees an ad can be told when the app is out. If ads are paid for before
that day, a waitlist is worth its cost, and this decision is the one to change. The words are in
two places, here and in the store listing, and have to be kept the same by hand. The pictures are
from the browser until there is a build on a phone.
