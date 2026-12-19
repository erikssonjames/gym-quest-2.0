package com.heroweight.social.feed;

import com.heroweight.identity.UserDirectory;
import com.heroweight.platform.ApiException;
import com.heroweight.platform.Wording;
import com.heroweight.platform.IdLocks;
import com.heroweight.platform.Ids;
import com.heroweight.social.PostCommented;
import com.heroweight.social.PostReacted;
import com.heroweight.social.ReactionKind;
import com.heroweight.social.config.SocialProperties;
import com.heroweight.social.graph.Graph;
import com.heroweight.social.graph.Players;
import com.heroweight.social.ReportSubject;
import com.heroweight.social.report.Reports;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The feed as it is read, and what players do to its posts: react, comment, take off.
 *
 * <p>Nothing is copied to the people who follow somebody. A reader's feed is put together when it
 * is read: the posts of everybody they follow and their own, the newest first. Who may read whose
 * posts is {@link Graph}'s to say, and is asked every time, so a block or a private account takes
 * effect at once.
 */
@Service
public class Feed {

    private static final Logger log = LoggerFactory.getLogger(Feed.class);

    /** Higher than every id: the feed read from its newest post. */
    private static final UUID FROM_THE_TOP = UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff");

    /**
     * A post as one reader sees it.
     *
     * @param reactions how many reactions of each kind it has
     * @param mine the reader's own reaction, or null
     * @param comments how many comments it has
     */
    public record Shown(Post post, Players.Card author, Map<ReactionKind, Long> reactions, ReactionKind mine, long comments) {}

    /**
     * One stretch of a feed.
     *
     * @param next what to ask for the stretch after it with, or null at the end
     */
    public record Page(List<Shown> posts, UUID next) {}

    /**
     * A comment with whoever wrote it.
     *
     * @param removable whether the reader can remove it: they wrote it, or it is under their post
     */
    public record Written(Comment comment, Players.Card author, boolean removable) {}

    /**
     * One stretch of the comments under a post, the oldest of the stretch first.
     *
     * @param earlier what to ask for the stretch before it with, or null when it begins with the
     *     post's first comment
     */
    public record CommentPage(List<Written> comments, UUID earlier) {}

    private final PostRepository posts;
    private final ReactionRepository reactions;
    private final CommentRepository comments;
    private final Graph graph;
    private final Players players;
    private final Reports reports;
    private final UserDirectory users;
    private final SocialProperties properties;
    private final IdLocks locks;
    private final ApplicationEventPublisher publisher;
    private final Clock clock;

    Feed(
            PostRepository posts,
            ReactionRepository reactions,
            CommentRepository comments,
            Graph graph,
            Players players,
            Reports reports,
            UserDirectory users,
            SocialProperties properties,
            IdLocks locks,
            ApplicationEventPublisher publisher,
            Clock clock) {
        this.posts = posts;
        this.reactions = reactions;
        this.comments = comments;
        this.graph = graph;
        this.players = players;
        this.reports = reports;
        this.users = users;
        this.properties = properties;
        this.locks = locks;
        this.publisher = publisher;
        this.clock = clock;
    }

    /** The reader's feed: the posts of everybody they follow, and their own. */
    @Transactional(readOnly = true)
    public Page home(UUID readerId, UUID before) {
        Set<UUID> authors = new HashSet<>(graph.followedBy(readerId));
        authors.removeAll(users.bannedAmong(authors));
        authors.add(readerId);
        return page(readerId, authors, before);
    }

    /** One player's posts. {@code account_private} when the reader may not read them. */
    @Transactional(readOnly = true)
    public Page of(UUID readerId, UUID authorId, UUID before) {
        if (!graph.tie(readerId, authorId).visible()) {
            throw Graph.accountPrivate();
        }
        return page(readerId, Set.of(authorId), before);
    }

    /** One post. {@code post_not_found} for one the reader may not read, or that is off the feed. */
    @Transactional(readOnly = true)
    public Shown one(UUID readerId, UUID postId) {
        return shown(readerId, List.of(readable(readerId, postId))).getFirst();
    }

    /** Takes a post off the feed. Only its owner can; taking it off twice changes nothing. */
    @Transactional
    public void remove(UUID userId, UUID postId) {
        locks.lock(postId);
        Post post = posts.findById(postId)
                .filter(found -> found.getUserId().equals(userId))
                .orElseThrow(Feed::noSuchPost);
        if (post.isRemoved()) {
            return;
        }
        post.remove(RemovedBy.OWNER, clock.instant());
        reports.withdraw(ReportSubject.POST, postId, userId);
        log.atInfo().addKeyValue("postId", postId).log("post taken off the feed");
    }

    /** Reacts to a post, or changes the reaction. The same reaction again changes nothing. */
    @Transactional
    public Shown react(UUID readerId, UUID postId, ReactionKind kind) {
        // One reaction of a player to a post at a time, so that there is one row.
        locks.lock(readerId);
        Post post = readable(readerId, postId);
        Optional<Reaction> known = reactions.findByPostIdAndUserId(postId, readerId);
        if (known.isPresent()) {
            known.get().change(kind);
        } else {
            reactions.save(new Reaction(Ids.newId(), postId, readerId, kind, clock.instant()));
            if (!post.getUserId().equals(readerId)) {
                publisher.publishEvent(new PostReacted(postId, post.getUserId(), readerId, kind, post.getHeadline()));
            }
        }
        reactions.flush();
        return shown(readerId, List.of(post)).getFirst();
    }

    /** Takes the reader's reaction back. Fine when there was none. */
    @Transactional
    public Shown unreact(UUID readerId, UUID postId) {
        locks.lock(readerId);
        Post post = readable(readerId, postId);
        reactions.findByPostIdAndUserId(postId, readerId).ifPresent(reactions::delete);
        reactions.flush();
        return shown(readerId, List.of(post)).getFirst();
    }

    /**
     * A stretch of the comments under a post: the latest ones, or the ones before the comment
     * {@code before}. Within the stretch the oldest comes first, as a conversation is read.
     * Comments of players the reader is cut off from are left out, so a stretch can be shorter
     * than a full one and still have more before it.
     */
    @Transactional(readOnly = true)
    public CommentPage comments(UUID readerId, UUID postId, UUID before) {
        boolean ownPost = readable(readerId, postId).getUserId().equals(readerId);
        int size = properties.commentsPageSize();
        // One more than a stretch, to know whether there is another.
        Limit limit = Limit.of(size + 1);
        List<Comment> found;
        if (before == null) {
            found = comments.findByPostIdAndRemovedAtIsNullOrderByCreatedAtDescIdDesc(postId, limit);
        } else {
            // Also when that comment was removed since: it still says where the reader was.
            Comment from = comments.findById(before)
                    .filter(comment -> comment.getPostId().equals(postId))
                    .orElseThrow(Feed::noSuchComment);
            found = comments.findEarlier(postId, from.getCreatedAt(), from.getId(), limit);
        }
        boolean more = found.size() > size;
        List<Comment> stretch = new ArrayList<>(more ? found.subList(0, size) : found);
        UUID earlier = more ? stretch.getLast().getId() : null;
        Set<UUID> hidden = new HashSet<>(graph.cutOffFrom(readerId));
        hidden.addAll(users.bannedAmong(stretch.stream().map(Comment::getUserId).collect(Collectors.toSet())));
        stretch.removeIf(comment -> hidden.contains(comment.getUserId()));
        Map<UUID, Players.Card> authors = cardsOf(readerId, stretch.stream().map(Comment::getUserId).toList());
        return new CommentPage(
                stretch.reversed().stream()
                        .map(comment -> new Written(
                                comment,
                                authors.get(comment.getUserId()),
                                ownPost || comment.getUserId().equals(readerId)))
                        .toList(),
                earlier);
    }

    /**
     * Writes a comment under a post. The phone names the comment, so sending it again writes it
     * once.
     */
    @Transactional
    public Written comment(UUID readerId, UUID postId, UUID commentId, String text) {
        locks.lock(commentId);
        Optional<Comment> sent = comments.findById(commentId);
        if (sent.isPresent()) {
            Comment known = sent.get();
            if (!known.getUserId().equals(readerId) || !known.getPostId().equals(postId)) {
                throw new ApiException(
                        HttpStatus.CONFLICT, "comment_mismatch", "That is not what was written under this id.");
            }
            return written(readerId, known);
        }
        // One comment of a player at a time, so that the count below holds.
        locks.lock(readerId);
        Post post = readable(readerId, postId);
        Wording.check(text);
        Instant now = clock.instant();
        if (comments.countByUserIdAndCreatedAtAfter(readerId, now.minus(Duration.ofHours(1)))
                >= properties.commentsPerHour()) {
            throw new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS, "too_many_comments", "That is a lot of comments. Try again in a while.");
        }
        Comment comment = comments.save(new Comment(commentId, postId, readerId, text.strip(), now));
        if (!post.getUserId().equals(readerId)) {
            publisher.publishEvent(
                    new PostCommented(postId, commentId, post.getUserId(), readerId, comment.getBody()));
        }
        log.atInfo().addKeyValue("postId", postId).addKeyValue("commentId", commentId).log("comment written");
        return written(readerId, comment);
    }

    /** Removes a comment. Whoever wrote it can, and so can the owner of the post. Fine when it is gone already. */
    @Transactional
    public void removeComment(UUID userId, UUID postId, UUID commentId) {
        locks.lock(commentId);
        Comment comment = comments.findById(commentId)
                .filter(found -> found.getPostId().equals(postId))
                .orElseThrow(Feed::noSuchComment);
        boolean author = comment.getUserId().equals(userId);
        boolean postOwner =
                posts.findById(postId).filter(post -> post.getUserId().equals(userId)).isPresent();
        if (!author && !postOwner) {
            throw noSuchComment();
        }
        if (comment.remove(author ? RemovedBy.OWNER : RemovedBy.POST_OWNER, clock.instant())) {
            reports.withdraw(ReportSubject.COMMENT, commentId, comment.getUserId());
            log.atInfo().addKeyValue("postId", postId).addKeyValue("commentId", commentId).log("comment removed");
        }
    }

    /** Removes every reaction and comment of a user, when their account is erased. */
    @Transactional
    public void eraseAllOf(UUID userId) {
        reactions.deleteByUserId(userId);
        comments.deleteByUserId(userId);
    }

    private Page page(UUID readerId, Set<UUID> authors, UUID before) {
        int size = properties.feedPageSize();
        // One more than a page, to know whether there is another.
        List<Post> found = posts.findShown(authors, before == null ? FROM_THE_TOP : before, Limit.of(size + 1));
        boolean more = found.size() > size;
        List<Post> page = more ? found.subList(0, size) : found;
        return new Page(shown(readerId, page), more ? page.getLast().getId() : null);
    }

    /** A post on the feed whose author the reader may read. */
    private Post readable(UUID readerId, UUID postId) {
        return posts.findShown(postId)
                .filter(post -> graph.canRead(readerId, post.getUserId()))
                .orElseThrow(Feed::noSuchPost);
    }

    /** Posts with everything a reader sees on them, read once for all of them. */
    private List<Shown> shown(UUID readerId, List<Post> page) {
        if (page.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = page.stream().map(Post::getId).toList();
        Map<UUID, Map<ReactionKind, Long>> counts = new HashMap<>();
        for (ReactionRepository.Count count : reactions.countByPost(ids)) {
            counts.computeIfAbsent(count.getPostId(), post -> new EnumMap<>(ReactionKind.class))
                    .put(count.getKind(), count.getCount());
        }
        Map<UUID, ReactionKind> mine = reactions.findByUserIdAndPostIdIn(readerId, ids).stream()
                .collect(Collectors.toMap(Reaction::getPostId, Reaction::getKind));
        Map<UUID, Long> commented = comments.countByPost(ids).stream()
                .collect(Collectors.toMap(CommentRepository.Count::getPostId, CommentRepository.Count::getCount));
        Map<UUID, Players.Card> authors = cardsOf(readerId, page.stream().map(Post::getUserId).toList());
        return page.stream()
                .map(post -> new Shown(
                        post,
                        authors.get(post.getUserId()),
                        counts.getOrDefault(post.getId(), Map.of()),
                        mine.get(post.getId()),
                        commented.getOrDefault(post.getId(), 0L)))
                .toList();
    }

    private Written written(UUID readerId, Comment comment) {
        return new Written(comment, cardsOf(readerId, List.of(comment.getUserId())).get(comment.getUserId()), true);
    }

    private Map<UUID, Players.Card> cardsOf(UUID readerId, List<UUID> userIds) {
        return players.cards(readerId, userIds.stream().distinct().toList()).stream()
                .collect(Collectors.toMap(Players.Card::id, Function.identity()));
    }

    private static ApiException noSuchPost() {
        return new ApiException(HttpStatus.NOT_FOUND, "post_not_found", "There is no such post.");
    }

    private static ApiException noSuchComment() {
        return new ApiException(HttpStatus.NOT_FOUND, "comment_not_found", "There is no such comment.");
    }
}
