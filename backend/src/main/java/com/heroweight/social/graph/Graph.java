package com.heroweight.social.graph;

import com.heroweight.identity.UserDirectory;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.IdLocks;
import com.heroweight.platform.Ids;
import com.heroweight.social.FollowRequested;
import com.heroweight.social.FollowStarted;
import com.heroweight.social.config.SocialProperties;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Who follows whom, who has blocked whom, and whose account is private: everything that decides
 * whether one player sees another.
 *
 * <p>Following is one-way. A public account is followed at once; a private one is asked, and its
 * owner accepts or turns the request down. A block ends what is between two players in both
 * directions and keeps either from seeing the other. To the one who is blocked the other player
 * is simply not there.
 */
@Service
public class Graph {

    private static final Logger log = LoggerFactory.getLogger(Graph.class);

    /** How one player stands to another: not at all, as somebody who has asked, or as a follower. */
    public enum Relation {
        NONE,
        REQUESTED,
        FOLLOWING
    }

    /**
     * How a reader stands to another player.
     *
     * @param relation whether the reader follows them
     * @param followsReader whether they follow the reader
     * @param blocked whether the reader has blocked them
     * @param privateAccount whether their account is private
     * @param visible whether the reader may see what they post and whom they follow
     */
    public record Tie(Relation relation, boolean followsReader, boolean blocked, boolean privateAccount, boolean visible) {}

    private final FollowRepository follows;
    private final BlockRepository blocks;
    private final SocialPlayerRepository players;
    private final UserDirectory users;
    private final SocialProperties properties;
    private final IdLocks locks;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    Graph(
            FollowRepository follows,
            BlockRepository blocks,
            SocialPlayerRepository players,
            UserDirectory users,
            SocialProperties properties,
            IdLocks locks,
            ApplicationEventPublisher publisher,
            Clock clock) {
        this.follows = follows;
        this.blocks = blocks;
        this.players = players;
        this.users = users;
        this.properties = properties;
        this.locks = locks;
        this.publisher = publisher;
        this.clock = clock;
    }

    /**
     * Follows a player, or asks to when their account is private. Doing it again changes nothing.
     * Returns where the follow stands.
     */
    @Transactional
    public Relation follow(UUID followerId, UUID followeeId) {
        if (followerId.equals(followeeId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "cannot_follow_self", "You cannot follow yourself.");
        }
        lockPair(followerId, followeeId);
        requireReachable(followerId, followeeId);
        Optional<Follow> known = follows.findByFollowerIdAndFolloweeId(followerId, followeeId);
        if (known.isPresent()) {
            return relationOf(known.get());
        }
        boolean requested = isPrivate(followeeId);
        follows.save(new Follow(Ids.newId(), followerId, followeeId, requested, clock.instant()));
        publisher.publishEvent(
                requested
                        ? new FollowRequested(followerId, followeeId)
                        : new FollowStarted(followerId, followeeId, false));
        log.atInfo()
                .addKeyValue("followeeId", followeeId)
                .addKeyValue("requested", requested)
                .log("follow started");
        return requested ? Relation.REQUESTED : Relation.FOLLOWING;
    }

    /** Stops following a player, or takes a request back. Fine when there was nothing. */
    @Transactional
    public void unfollow(UUID followerId, UUID followeeId) {
        lockPair(followerId, followeeId);
        follows.findByFollowerIdAndFolloweeId(followerId, followeeId).ifPresent(follow -> {
            follows.delete(follow);
            log.atInfo().addKeyValue("followeeId", followeeId).log("follow ended");
        });
    }

    /** The requests that wait for a player to answer, the latest first. */
    @Transactional(readOnly = true)
    public List<Follow> requestsTo(UUID followeeId) {
        return follows.findByFolloweeIdAndStatusOrderByCreatedAtDescIdDesc(
                followeeId, FollowStatus.REQUESTED, Limit.of(properties.playersListed()));
    }

    /** Lets somebody who asked follow. Accepting twice changes nothing; {@code request_not_found} without a request. */
    @Transactional
    public void accept(UUID followeeId, UUID followerId) {
        lockPair(followerId, followeeId);
        Follow follow = follows.findByFollowerIdAndFolloweeId(followerId, followeeId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "request_not_found", "That player has not asked to follow you."));
        if (follow.accept(clock.instant())) {
            publisher.publishEvent(new FollowStarted(followerId, followeeId, true));
            log.atInfo().addKeyValue("followerId", followerId).log("follow request accepted");
        }
    }

    /**
     * Turns a request down, or removes somebody who follows already. The follower is not told. Fine
     * when there was nothing.
     */
    @Transactional
    public void removeFollower(UUID followeeId, UUID followerId) {
        lockPair(followerId, followeeId);
        follows.findByFollowerIdAndFolloweeId(followerId, followeeId).ifPresent(follow -> {
            follows.delete(follow);
            log.atInfo().addKeyValue("followerId", followerId).log("follower removed");
        });
    }

    /** Whether a player's account is private. */
    @Transactional(readOnly = true)
    public boolean isPrivate(UUID userId) {
        return players.findById(userId).map(SocialPlayer::isPrivateAccount).orElse(false);
    }

    /** Whether a player's milestones post themselves to the feed. They do until the player says otherwise. */
    @Transactional(readOnly = true)
    public boolean postsMilestones(UUID userId) {
        return players.findById(userId).map(SocialPlayer::postsMilestones).orElse(true);
    }

    /**
     * Switches the posts a player's milestones make by themselves on or off. Off, nothing is
     * posted for them from now on. What is on the feed already stays there, and what is reached
     * while it is off is not posted afterwards when it is switched back on.
     */
    @Transactional
    public void setPostsMilestones(UUID userId, boolean postsMilestones) {
        locks.lock(userId);
        Instant now = clock.instant();
        SocialPlayer player =
                players.findById(userId).orElseGet(() -> players.save(new SocialPlayer(userId, false, now)));
        if (player.postsMilestones() != postsMilestones) {
            player.setPostsMilestones(postsMilestones, now);
            log.atInfo().addKeyValue("postsMilestones", postsMilestones).log("automatic posts switched");
        }
    }

    /**
     * Makes an account private or public. Whoever follows it keeps following. An account that
     * becomes public lets in everybody who was waiting: there is nothing left to ask for.
     */
    @Transactional
    public void setPrivate(UUID userId, boolean privateAccount) {
        locks.lock(userId);
        Instant now = clock.instant();
        Optional<SocialPlayer> known = players.findById(userId);
        if (known.map(SocialPlayer::isPrivateAccount).orElse(false) == privateAccount) {
            return;
        }
        known.ifPresentOrElse(
                player -> player.setPrivateAccount(privateAccount, now),
                () -> players.save(new SocialPlayer(userId, privateAccount, now)));
        if (!privateAccount) {
            for (Follow waiting : follows.findByFolloweeIdAndStatus(userId, FollowStatus.REQUESTED)) {
                waiting.accept(now);
                publisher.publishEvent(new FollowStarted(waiting.getFollowerId(), userId, true));
            }
        }
        log.atInfo().addKeyValue("privateAccount", privateAccount).log("account privacy changed");
    }

    /**
     * Blocks a player. Whatever follow there was between the two ends, in both directions. Doing it
     * again changes nothing.
     */
    @Transactional
    public void block(UUID blockerId, UUID blockedId) {
        if (blockerId.equals(blockedId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "cannot_block_self", "You cannot block yourself.");
        }
        lockPair(blockerId, blockedId);
        if (!users.exists(blockedId)) {
            throw noSuchPlayer();
        }
        if (blocks.findByBlockerIdAndBlockedId(blockerId, blockedId).isPresent()) {
            return;
        }
        blocks.save(new Block(Ids.newId(), blockerId, blockedId, clock.instant()));
        follows.deleteBetween(blockerId, blockedId);
        log.atInfo().addKeyValue("blockedId", blockedId).log("player blocked");
    }

    /** Ends a block. The follows it ended do not come back. Fine when there was none. */
    @Transactional
    public void unblock(UUID blockerId, UUID blockedId) {
        lockPair(blockerId, blockedId);
        blocks.findByBlockerIdAndBlockedId(blockerId, blockedId).ifPresent(block -> {
            blocks.delete(block);
            log.atInfo().addKeyValue("blockedId", blockedId).log("player unblocked");
        });
    }

    /** Whom a player has blocked, the latest first. */
    @Transactional(readOnly = true)
    public List<Block> blocksOf(UUID blockerId) {
        return blocks.findByBlockerIdOrderByCreatedAtDescIdDesc(blockerId);
    }

    /**
     * The players a reader does not get to see and who do not get to see the reader: everybody on
     * the other side of a block, whoever set it.
     */
    @Transactional(readOnly = true)
    public Set<UUID> cutOffFrom(UUID readerId) {
        Set<UUID> cutOff = new HashSet<>();
        for (Block block : blocks.findInvolving(readerId)) {
            cutOff.add(block.getBlockerId().equals(readerId) ? block.getBlockedId() : block.getBlockerId());
        }
        return cutOff;
    }

    /** Everybody a player follows. */
    @Transactional(readOnly = true)
    public Set<UUID> followedBy(UUID followerId) {
        return follows.findFolloweeIds(followerId);
    }

    /** Who follows a player, the latest first. */
    @Transactional(readOnly = true)
    public List<UUID> followersOf(UUID userId) {
        return follows
                .findByFolloweeIdAndStatusOrderByCreatedAtDescIdDesc(
                        userId, FollowStatus.FOLLOWING, Limit.of(properties.playersListed()))
                .stream()
                .map(Follow::getFollowerId)
                .toList();
    }

    /** Whom a player follows, the latest first. */
    @Transactional(readOnly = true)
    public List<UUID> followedByLatestFirst(UUID userId) {
        return follows
                .findByFollowerIdAndStatusOrderByCreatedAtDescIdDesc(
                        userId, FollowStatus.FOLLOWING, Limit.of(properties.playersListed()))
                .stream()
                .map(Follow::getFolloweeId)
                .toList();
    }

    public long followerCount(UUID userId) {
        return follows.countByFolloweeIdAndStatus(userId, FollowStatus.FOLLOWING);
    }

    public long followingCount(UUID userId) {
        return follows.countByFollowerIdAndStatus(userId, FollowStatus.FOLLOWING);
    }

    public long requestCount(UUID userId) {
        return follows.countByFolloweeIdAndStatus(userId, FollowStatus.REQUESTED);
    }

    /**
     * How a reader stands to another player. {@code player_not_found} for a player who is not
     * there, who is banned, or who has blocked the reader: the three look the same from outside.
     */
    @Transactional(readOnly = true)
    public Tie tie(UUID readerId, UUID otherId) {
        if (readerId.equals(otherId)) {
            return new Tie(Relation.NONE, false, false, isPrivate(otherId), true);
        }
        if (!users.exists(otherId)
                || !users.bannedAmong(List.of(otherId)).isEmpty()
                || blocks.findByBlockerIdAndBlockedId(otherId, readerId).isPresent()) {
            throw noSuchPlayer();
        }
        boolean blocked = blocks.findByBlockerIdAndBlockedId(readerId, otherId).isPresent();
        Relation relation = follows.findByFollowerIdAndFolloweeId(readerId, otherId)
                .map(Graph::relationOf)
                .orElse(Relation.NONE);
        boolean followsReader = follows.findByFollowerIdAndFolloweeId(otherId, readerId)
                .filter(follow -> follow.getStatus() == FollowStatus.FOLLOWING)
                .isPresent();
        boolean privateAccount = isPrivate(otherId);
        return new Tie(
                relation,
                followsReader,
                blocked,
                privateAccount,
                !blocked && (!privateAccount || relation == Relation.FOLLOWING));
    }

    /** How a reader stands to each of several players as a follower. Players they do not follow are left out. */
    @Transactional(readOnly = true)
    public Map<UUID, Relation> relationsTo(UUID readerId, Collection<UUID> otherIds) {
        Map<UUID, Relation> relations = new HashMap<>();
        if (otherIds.isEmpty()) {
            return relations;
        }
        for (Follow follow : follows.findByFollowerIdAndFolloweeIdIn(readerId, Set.copyOf(otherIds))) {
            relations.put(follow.getFolloweeId(), relationOf(follow));
        }
        return relations;
    }

    /**
     * Which of these authors a reader may read: themselves, everybody they follow, and every
     * public account, without the banned and without anybody on the other side of a block.
     */
    @Transactional(readOnly = true)
    public Set<UUID> readableAmong(UUID readerId, Collection<UUID> authorIds) {
        Set<UUID> authors = new HashSet<>(authorIds);
        if (authors.isEmpty()) {
            return authors;
        }
        authors.removeAll(cutOffFrom(readerId));
        authors.removeAll(users.bannedAmong(authors));
        Set<UUID> closed = new HashSet<>(players.findPrivateAmong(authors));
        closed.remove(readerId);
        if (!closed.isEmpty()) {
            closed.removeAll(follows.findFolloweeIds(readerId));
            authors.removeAll(closed);
        }
        return authors;
    }

    /** Whether a reader may read what this author posts. */
    @Transactional(readOnly = true)
    public boolean canRead(UUID readerId, UUID authorId) {
        return readableAmong(readerId, List.of(authorId)).contains(authorId);
    }

    /** Removes everything the graph holds of a user, when their account is erased. */
    @Transactional
    public void eraseAllOf(UUID userId) {
        follows.deleteAllOf(userId);
        blocks.deleteAllOf(userId);
        players.findById(userId).ifPresent(players::delete);
    }

    /** A follow needs somebody to follow: an account that is there, not banned, and with no block between the two. */
    private void requireReachable(UUID followerId, UUID followeeId) {
        if (!users.exists(followeeId)
                || !users.bannedAmong(List.of(followeeId)).isEmpty()
                || cutOffFrom(followerId).contains(followeeId)) {
            throw noSuchPlayer();
        }
    }

    /** Two changes to the same pair of players take turns, whichever of the two starts them. */
    private void lockPair(UUID one, UUID other) {
        if (one.compareTo(other) < 0) {
            locks.lock(one);
            locks.lock(other);
        } else {
            locks.lock(other);
            locks.lock(one);
        }
    }

    private static Relation relationOf(Follow follow) {
        return follow.getStatus() == FollowStatus.FOLLOWING ? Relation.FOLLOWING : Relation.REQUESTED;
    }

    public static ApiException accountPrivate() {
        return new ApiException(
                HttpStatus.FORBIDDEN, "account_private", "This account is private. Follow it to see more.");
    }

    public static ApiException noSuchPlayer() {
        return new ApiException(HttpStatus.NOT_FOUND, "player_not_found", "There is no such player.");
    }
}
