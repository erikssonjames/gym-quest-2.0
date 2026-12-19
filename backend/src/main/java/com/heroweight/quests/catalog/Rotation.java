package com.heroweight.quests.catalog;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Which quests a day or a week has. Every period gets one quest per slot, the same for every
 * player. They are drawn the first time anybody asks about the period, and kept in
 * {@code quest_rotation}: a period that was drawn stays as it is, whatever is added to the pool
 * later.
 *
 * <p>The draw is made up from the date, so it needs no state: the same period always starts from
 * the same pick. The one thing it looks at is the period before, so that a slot does not ask for
 * the same thing twice in a row.
 */
@Service
public class Rotation {

    private static final Logger log = LoggerFactory.getLogger(Rotation.class);

    private final QuestCatalog catalog;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate ownTransaction;

    Rotation(QuestCatalog catalog, JdbcTemplate jdbc, PlatformTransactionManager transactions) {
        this.catalog = catalog;
        this.jdbc = jdbc;
        // Drawing writes, and is asked for from requests that only read.
        this.ownTransaction = new TransactionTemplate(transactions);
        this.ownTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * The quests of one day or one week, in the order of their slots.
     *
     * @param period the day, or the Monday of the week
     */
    public List<Quest> of(QuestKind kind, LocalDate period) {
        Map<Integer, String> drawn = stored(kind, period);
        if (drawn.size() < slotsOf(kind).size()) {
            ownTransaction.executeWithoutResult(status -> draw(kind, period));
            drawn = stored(kind, period);
        }
        List<Quest> quests = new ArrayList<>();
        drawn.values().forEach(id -> catalog.quest(id).ifPresent(quests::add));
        return quests;
    }

    /** Whether this quest is one of the period's. Draws nothing: a period nobody played has no quests to claim. */
    public boolean has(QuestKind kind, LocalDate period, String questId) {
        return stored(kind, period).containsValue(questId);
    }

    private void draw(QuestKind kind, LocalDate period) {
        // One draw of a period at a time. The lock is let go when this transaction ends.
        jdbc.query("select pg_advisory_xact_lock(?)", row -> {}, lockKey(kind, period));
        Map<Integer, String> have = stored(kind, period);
        Map<Integer, String> before = stored(kind, Periods.before(kind, period));
        long ordinal = kind == QuestKind.WEEKLY ? period.toEpochDay() / 7 : period.toEpochDay();

        slotsOf(kind).forEach((slot, pool) -> {
            if (have.containsKey(slot)) {
                return;
            }
            int pick = (int) Math.floorMod(mix(ordinal * 31 + slot), (long) pool.size());
            if (pool.size() > 1 && pool.get(pick).getId().equals(before.get(slot))) {
                pick = (pick + 1) % pool.size();
            }
            jdbc.update(
                    "insert into quest_rotation (kind, period_start, slot, quest_id) values (?, ?, ?, ?) "
                            + "on conflict do nothing",
                    kind.name(),
                    period,
                    slot,
                    pool.get(pick).getId());
            log.atInfo()
                    .addKeyValue("questKind", kind)
                    .addKeyValue("period", period)
                    .addKeyValue("questId", pool.get(pick).getId())
                    .log("quest drawn");
        });
    }

    /** The quests in play of one kind, by slot, each slot's in a fixed order. */
    private Map<Integer, List<Quest>> slotsOf(QuestKind kind) {
        return catalog.questsOf(kind).stream().collect(Collectors.groupingBy(Quest::getSlot, TreeMap::new, Collectors.toList()));
    }

    private Map<Integer, String> stored(QuestKind kind, LocalDate period) {
        Map<Integer, String> bySlot = new TreeMap<>();
        jdbc.query(
                "select slot, quest_id from quest_rotation where kind = ? and period_start = ?",
                row -> {
                    bySlot.put(row.getInt("slot"), row.getString("quest_id"));
                },
                kind.name(),
                period);
        return bySlot;
    }

    private static long lockKey(QuestKind kind, LocalDate period) {
        UUID name = UUID.nameUUIDFromBytes(("quest-rotation:" + kind + ":" + period).getBytes(StandardCharsets.UTF_8));
        return name.getMostSignificantBits() ^ name.getLeastSignificantBits();
    }

    /** Scatters consecutive numbers (SplitMix64's finishing step), so that neighbouring days pick apart. */
    private static long mix(long value) {
        long z = value + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
