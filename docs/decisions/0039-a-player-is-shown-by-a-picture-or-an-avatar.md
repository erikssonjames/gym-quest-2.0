# 39. A player is shown by a picture or an avatar

The first walk through the app asked for profile pictures, and for an avatar for players who do not
want one. A picture is the first thing in HeroWeight that a player uploads for everybody to see.

**Decision.**

- **Everybody has an avatar from the start.** Twelve animals are drawn by the app as data, like the
  rank emblems ([decision 30](0030-the-art-is-drawn-from-numbers-in-the-app.md)). Who chose none gets
  one by their id, the same on every phone. The backend keeps only the name of the one chosen, so a
  new drawing needs no new backend, and an app without the drawing falls back to the one by id.
- **One or the other.** Choosing an avatar removes the picture; taking the picture down brings the
  avatar back.
- **The backend draws the picture again** as a square JPEG of 512 pixels. The file that was sent is
  never kept, and neither is what was in it, such as where the photo was taken.
- **Pictures are rows in PostgreSQL** (`profile_picture`), not objects in the bucket. They are small,
  they are in the backup and the export, and they are erased with the account. Production has no
  bucket yet.
- **A picture has a random id of its own and can be read without signing in,** because an image
  element sends no token. The id is only handed out next to the player, and a new picture is a new
  id, so an address never shows something else than before.
- **Names, levels and faces are everybody's.** Privacy covers the feed and the lists of followers
  ([decision 27](0027-following-is-one-way-and-an-account-can-be-private.md)), and the app says so where the
  picture is chosen.
- **A picture that breaks the terms** is reported like its player, and an admin takes it down from the
  player's screen. The player is told. It is not a sanction, and they can choose another.

**Why not the others.**

- **The object store:** a second place to back up, erase and export, for files of some fifty
  kilobytes.
- **A picture from another service** (Gravatar, Google): it tells that service who looks at whom.

**Consequence.** Pictures grow the database. At fifty kilobytes each, ten thousand players are half a
gigabyte; past that they move to the store, and only `identity.account.ProfilePictures` knows where
they are.
