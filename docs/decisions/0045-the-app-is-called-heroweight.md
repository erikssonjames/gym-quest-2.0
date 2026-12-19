# 45. The app is called HeroWeight

**Decision.** The app is HeroWeight, written with a capital H and W. The name is the same
everywhere: what players read, the Java packages (`com.heroweight`), the bundle id and Android package
(`com.jameseriksson.heroweight`), the images, the databases, the metrics, the alerts, and the
addresses (`heroweight.jameseriksson.com`, `heroweight-api.jameseriksson.com`).

**Why.** At least seven other apps in the two stores had the name it was built under, and most of
them were also training turned into a game. Somebody who saw an advertisement and searched for the
name would have found one of those. Nobody had installed ours yet, so a bundle id, an address and a
key on the phone could still change without leaving anybody behind. After the first release they
cannot.

HeroWeight had no match in the App Store in Sweden and the United States, or in Google Play in Sweden,
on 2026-12-19.

**Consequence.** The old name is still written in one migration, `V23__renamed_packages.sql`:
events that waited for their listener were stored with the names of the classes, and it points them
at the new ones. Migrations are never edited, so it stays. The history of the repository has it too.

Agreed to terms are not asked for again: the name of the app changed, not what was agreed or with
whom.

`docker-compose.yml` names its project, so the local services start with volumes of their own. The
ones from before are still on a developer's machine until they are removed by hand.

Trademarks were not searched when this was written. That has to happen before the name is in a store
(`docs/beta.md`).
