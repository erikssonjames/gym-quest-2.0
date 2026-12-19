package com.heroweight.quests.catalog;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The quests and badges the game has. They are read once and kept, because they only change with
 * a migration, and a migration only runs when the service starts. A retired quest stays known, so
 * that a claim made on it can still be read.
 */
@Service
public class QuestCatalog {

    private record Loaded(Map<String, Quest> quests, List<Badge> badges) {}

    private final QuestRepository quests;
    private final BadgeRepository badges;
    private final Clock clock;
    private volatile Loaded loaded;

    QuestCatalog(QuestRepository quests, BadgeRepository badges, Clock clock) {
        this.quests = quests;
        this.badges = badges;
        this.clock = clock;
    }

    /** One quest by its id, retired or not. */
    @Transactional(readOnly = true)
    public Optional<Quest> quest(String id) {
        return Optional.ofNullable(load().quests().get(id));
    }

    /** The quests of one kind that are in play, in a fixed order: by slot or position, then by id. */
    @Transactional(readOnly = true)
    public List<Quest> questsOf(QuestKind kind) {
        Instant now = clock.instant();
        return load().quests().values().stream()
                .filter(quest -> quest.getKind() == kind && quest.isActive(now))
                .sorted(Comparator.comparing(QuestCatalog::place).thenComparing(Quest::getId))
                .toList();
    }

    /** The badges that are in play, in the order they are listed. */
    @Transactional(readOnly = true)
    public List<Badge> badges() {
        Instant now = clock.instant();
        return load().badges().stream().filter(badge -> badge.isActive(now)).toList();
    }

    /** One badge by its id, retired or not. */
    @Transactional(readOnly = true)
    public Optional<Badge> badge(String id) {
        return load().badges().stream().filter(badge -> badge.getId().equals(id)).findFirst();
    }

    private static int place(Quest quest) {
        return quest.getKind().periodic() ? quest.getSlot() : quest.getPosition();
    }

    private Loaded load() {
        Loaded known = loaded;
        if (known == null) {
            known = new Loaded(
                    quests.findAll().stream().collect(Collectors.toUnmodifiableMap(Quest::getId, Function.identity())),
                    badges.findAll().stream()
                            .sorted(Comparator.comparingInt(Badge::getPosition))
                            .toList());
            loaded = known;
        }
        return known;
    }
}
