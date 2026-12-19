# 1. One Spring Boot service, split into enforced modules

**Decision.** The backend is a single Spring Boot application. Each domain is a module (a top-level
package under `com.heroweight`), and a Spring Modulith test fails the build when one module reaches into
another's internals. Modules talk through domain events stored in a Postgres outbox.

**Why.** One developer and one small server: several services would cost more to run and deploy than
they return. The domains are still clearly separate (training, progression, quests, social), and
enforced boundaries keep them that way, so a module can be extracted later if it ever needs to be.

**Consequence.** Cross-module features are written as event handlers, not direct calls into another
module's repositories.
