package com.heroweight.progression;

import com.heroweight.progression.ledger.Ledger;
import com.heroweight.progression.ledger.PlayerProgress;
import com.heroweight.progression.ledger.PlayerProgressRepository;
import com.heroweight.progression.rules.Rules;
import com.heroweight.progression.rules.RulesInForce;
import com.heroweight.training.Skill;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * What a module that shows players to each other may ask progression: the overall level and the
 * rank of each, and for a player's profile where they stand in everything. Like every level it is
 * worked out from the XP with the rules in force, when it is asked for. Held XP is the player's own
 * business and is never in it.
 */
@Service
public class PlayerLevels {

    /** Where a player stands, as other players see it. */
    public record Level(int level, String rankId, String rankName) {}

    /** A rank, and the level it begins at. */
    public record RankShown(String id, String name, int level) {}

    /** Where a player stands in one skill. */
    public record SkillLevel(Skill skill, int level, long xp, long xpIntoLevel, long xpForLevel) {}

    /**
     * Where a player stands in everything, as their profile shows it to anybody.
     *
     * @param nextRank null at the last rank
     */
    public record Standing(
            int level,
            long totalXp,
            long xpIntoLevel,
            long xpForLevel,
            RankShown rank,
            RankShown nextRank,
            int totalLevel,
            List<SkillLevel> skills) {}

    private final PlayerProgressRepository players;
    private final RulesInForce rules;
    private final Ledger ledger;

    PlayerLevels(PlayerProgressRepository players, RulesInForce rules, Ledger ledger) {
        this.players = players;
        this.rules = rules;
        this.ledger = ledger;
    }

    /** Where one player stands, without what is held of their XP. */
    @Transactional(readOnly = true)
    public Standing standingOf(UUID userId) {
        Ledger.Progress progress = ledger.progressOf(userId);
        return new Standing(
                progress.overall().level(),
                progress.totalXp(),
                progress.overall().xpIntoLevel(),
                progress.overall().xpForLevel(),
                shown(progress.rank()),
                progress.nextRank() == null ? null : shown(progress.nextRank()),
                progress.totalLevel(),
                progress.skills().stream()
                        .map(skill -> new SkillLevel(
                                skill.skill(),
                                skill.standing().level(),
                                skill.xp(),
                                skill.standing().xpIntoLevel(),
                                skill.standing().xpForLevel()))
                        .toList());
    }

    private static RankShown shown(Rules.Rank rank) {
        return new RankShown(rank.id(), rank.name(), rank.level());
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
