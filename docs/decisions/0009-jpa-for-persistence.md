# 9. Aggregates are persisted with JPA

**Decision.** Modules store their aggregates with Spring Data JPA (Hibernate). Flyway stays the only
thing that changes the schema: Hibernate runs with `ddl-auto: validate`, so the service refuses to start
when an entity and its table disagree. Open-session-in-view is off.

**Why.** The roadmap leaned towards Spring Data JDBC because it maps one aggregate to one repository
with nothing hidden. JPA was chosen when section 1 started: it is the mapping most Spring developers
already know, and later modules (workouts with their sets, quests with their progress) get change
tracking and collection mapping without hand-written SQL.

**Consequence.** To keep the hidden parts of JPA from leaking between modules:

- An entity never references an entity of another module, and inside a module refers to another
  aggregate by id (`UUID userId`), not by association. No lazy loading across aggregates.
- Ids are assigned before saving (`Ids.newId()` or the phone's UUIDv7), so entities extend
  `platform.AssignedIdEntity`, which tells Spring Data when a save is an insert.
- Entities are loaded and changed inside one `@Transactional` service method and never leave it:
  controllers return DTOs.
- The job lock (ShedLock) keeps using plain JDBC.
