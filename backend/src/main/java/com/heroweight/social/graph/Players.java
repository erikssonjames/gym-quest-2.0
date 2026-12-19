package com.heroweight.social.graph;

import com.heroweight.identity.Face;
import com.heroweight.identity.UserDirectory;
import com.heroweight.progression.PlayerLevels;
import com.heroweight.social.config.SocialProperties;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Players as other players see them: the name they go by and the face next to it, their level and
 * rank, and how the reader stands to them. The name and the face are identity's and the level
 * progression's; they are asked for when a player is shown, so none is ever out of date.
 */
@Service
public class Players {

    /**
     * A player in a list.
     *
     * @param username the name they go by, or null if they have not picked one
     * @param face their picture or avatar
     * @param relation whether the reader follows them
     */
    public record Card(
            UUID id,
            String username,
            Face face,
            PlayerLevels.Level level,
            Graph.Relation relation,
            boolean reader) {}

    /**
     * A player's page.
     *
     * @param followers how many players follow them
     * @param following how many players they follow
     */
    public record Page(Card card, Graph.Tie tie, long followers, long following) {}

    /** Somebody who has asked to follow the reader. */
    public record Request(Card card, Instant requestedAt) {}

    private final Graph graph;
    private final UserDirectory users;
    private final PlayerLevels levels;
    private final SocialProperties properties;

    Players(Graph graph, UserDirectory users, PlayerLevels levels, SocialProperties properties) {
        this.graph = graph;
        this.users = users;
        this.levels = levels;
        this.properties = properties;
    }

    /** One player's page. {@code player_not_found} for somebody the reader cannot know of. */
    @Transactional(readOnly = true)
    public Page page(UUID readerId, UUID userId) {
        Graph.Tie tie = graph.tie(readerId, userId);
        Card card = cards(readerId, List.of(userId)).getFirst();
        return new Page(card, tie, graph.followerCount(userId), graph.followingCount(userId));
    }

    /** The players whose username starts like this, by name, without the reader and without anybody cut off from them. */
    @Transactional(readOnly = true)
    public List<Card> find(UUID readerId, String usernameStart) {
        Set<UUID> cutOff = graph.cutOffFrom(readerId);
        List<UUID> found = users.findByUsername(usernameStart, properties.playersListed()).stream()
                .map(UserDirectory.Named::id)
                .filter(id -> !id.equals(readerId) && !cutOff.contains(id))
                .toList();
        return cards(readerId, found);
    }

    /** Who follows a player. {@code account_private} when the reader may not know. */
    @Transactional(readOnly = true)
    public List<Card> followersOf(UUID readerId, UUID userId) {
        requireVisible(readerId, userId);
        return shown(readerId, graph.followersOf(userId));
    }

    /** Whom a player follows. {@code account_private} when the reader may not know. */
    @Transactional(readOnly = true)
    public List<Card> followedBy(UUID readerId, UUID userId) {
        requireVisible(readerId, userId);
        return shown(readerId, graph.followedByLatestFirst(userId));
    }

    /** Who has asked to follow the reader, the latest first. */
    @Transactional(readOnly = true)
    public List<Request> requestsTo(UUID readerId) {
        List<Follow> waiting = graph.requestsTo(readerId);
        List<Card> cards = cards(readerId, waiting.stream().map(Follow::getFollowerId).toList());
        List<Request> requests = new ArrayList<>();
        for (int i = 0; i < waiting.size(); i++) {
            requests.add(new Request(cards.get(i), waiting.get(i).getCreatedAt()));
        }
        return requests;
    }

    /** Whom the reader has blocked, the latest first. */
    @Transactional(readOnly = true)
    public List<Card> blockedBy(UUID readerId) {
        return cards(readerId, graph.blocksOf(readerId).stream().map(Block::getBlockedId).toList());
    }

    /** These players as cards, in the order given. */
    @Transactional(readOnly = true)
    public List<Card> cards(UUID readerId, List<UUID> userIds) {
        Map<UUID, String> usernames = users.usernamesOf(userIds);
        Map<UUID, Face> faces = users.facesOf(userIds);
        Map<UUID, PlayerLevels.Level> levelOf = levels.of(userIds);
        Map<UUID, Graph.Relation> relations = graph.relationsTo(readerId, userIds);
        return userIds.stream()
                .map(id -> new Card(
                        id,
                        usernames.get(id),
                        faces.getOrDefault(id, Face.NONE),
                        levelOf.get(id),
                        relations.getOrDefault(id, Graph.Relation.NONE),
                        id.equals(readerId)))
                .toList();
    }

    /** A list of players without the banned and without anybody cut off from the reader. */
    private List<Card> shown(UUID readerId, Collection<UUID> userIds) {
        Set<UUID> hidden = new HashSet<>(graph.cutOffFrom(readerId));
        hidden.addAll(users.bannedAmong(userIds));
        return cards(readerId, userIds.stream().filter(id -> !hidden.contains(id)).toList());
    }

    private void requireVisible(UUID readerId, UUID userId) {
        if (!graph.tie(readerId, userId).visible()) {
            throw Graph.accountPrivate();
        }
    }
}
