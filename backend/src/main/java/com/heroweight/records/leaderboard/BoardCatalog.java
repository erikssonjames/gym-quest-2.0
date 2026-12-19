package com.heroweight.records.leaderboard;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The leaderboards the game has. They are read once and kept, because they only change with a
 * migration, and a migration only runs when the service starts.
 */
@Service
public class BoardCatalog {

    private final RecordBoardRepository boards;
    private final Clock clock;
    private volatile List<RecordBoard> loaded;

    BoardCatalog(RecordBoardRepository boards, Clock clock) {
        this.boards = boards;
        this.clock = clock;
    }

    /** The boards that are in play, in the order they are listed. */
    @Transactional(readOnly = true)
    public List<RecordBoard> boards() {
        Instant now = clock.instant();
        return load().stream().filter(board -> board.isActive(now)).toList();
    }

    /** One board that is in play, by its id. */
    @Transactional(readOnly = true)
    public Optional<RecordBoard> board(String id) {
        return boards().stream().filter(board -> board.getId().equals(id)).findFirst();
    }

    private List<RecordBoard> load() {
        List<RecordBoard> known = loaded;
        if (known == null) {
            known = boards.findAll().stream()
                    .sorted(Comparator.comparingInt(RecordBoard::getPosition).thenComparing(RecordBoard::getId))
                    .toList();
            loaded = known;
        }
        return known;
    }
}
