package com.heroweight.progression;

import com.heroweight.progression.ledger.PlayerProgress;
import com.heroweight.progression.ledger.PlayerProgressRepository;
import com.heroweight.progression.rules.Rules;
import com.heroweight.progression.rules.RulesInForce;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What a module that shows players to each other may ask progression: the overall level and the
 * rank of each. Like every level it is worked out from the XP with the rules in force, when it is
 * asked for.
 */
@Service
public class PlayerLevels {

    /** Where a player stands, as other players see it. */
    public record Level(int level, String rankId, String rankName) {}

    private final PlayerProgressRepository players;
    private final RulesInForce rules;

    PlayerLevels(PlayerProgressRepository players, RulesInForce rules) {
        this.players = players;
        this.rules = rules;
    }

    /** The level of each of these players. One who has earned nothing yet is at level 1. */
    @Transactional(readOnly = true)
    public Map<UUID, Level> of(Collection<UUID> userIds) {
        RulesInForce.Current current = rules.get();
        Map<UUID, Long> xp = new HashMap<>();
        for (PlayerProgress player : players.findAllById(userIds)) {
            xp.put(player.getId(), player.getTotalXp());
        }
        Map<UUID, Level> levels = new HashMap<>();
        for (UUID userId : userIds) {
            int level = current.overallCurve().levelAt(xp.getOrDefault(userId, 0L));
            Rules.Rank rank = current.rules().rankAt(level);
            levels.put(userId, new Level(level, rank.id(), rank.name()));
        }
        return levels;
    }
}
