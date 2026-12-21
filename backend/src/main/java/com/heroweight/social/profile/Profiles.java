package com.heroweight.social.profile;

import com.heroweight.progression.PlayerLevels;
import com.heroweight.quests.PlayerBadges;
import com.heroweight.records.PlayerRecords;
import com.heroweight.social.graph.Graph;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The game side of a player's profile: their levels, skills, streak, badges and latest records. It is
 * everybody's to see, whether the account is private or not, like the name and the level
 * ({@code docs/decisions/0054}); only a block or a ban hides it. Each module says what of its own is
 * shown, and nothing of it is kept here.
 */
@Service
public class Profiles {

    /** How many exercises with records a profile shows, the latest first. */
    static final int RECORDS_SHOWN = 3;

    public record Progress(
            PlayerLevels.Standing standing,
            PlayerBadges.Showcase badges,
            List<PlayerRecords.OfExercise> records) {}

    private final Graph graph;
    private final PlayerLevels levels;
    private final PlayerBadges badges;
    private final PlayerRecords records;

    Profiles(Graph graph, PlayerLevels levels, PlayerBadges badges, PlayerRecords records) {
        this.graph = graph;
        this.levels = levels;
        this.badges = badges;
        this.records = records;
    }

    /**
     * {@code player_not_found} for a player the reader cannot know of; {@code account_private} for one
     * the reader has blocked, of whom nothing is shown until the block ends.
     */
    @Transactional(readOnly = true)
    public Progress of(UUID readerId, UUID userId) {
        if (graph.tie(readerId, userId).blocked()) {
            throw Graph.accountPrivate();
        }
        return new Progress(
                levels.standingOf(userId), badges.of(userId), records.latest(userId, RECORDS_SHOWN));
    }
}
