package com.heroweight.recap.weekly;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface WeeklyReportRepository extends JpaRepository<WeeklyReport, UUID> {

    /** A report there is something to do about. */
    record Due(UUID id, UUID userId) {}

    /** The ones that have waited the longest first. */
    @Query("""
            select new com.heroweight.recap.weekly.WeeklyReportRepository$Due(r.id, r.userId) from WeeklyReport r
            where r.dueAt <= :now order by r.dueAt, r.id
            """)
    List<Due> findDue(Instant now, Limit limit);

    Optional<WeeklyReport> findByUserIdAndWeek(UUID userId, LocalDate week);

    /** The closed weeks from this one on. */
    List<WeeklyReport> findByUserIdAndWeekGreaterThanEqualAndStartsAtIsNotNull(UUID userId, LocalDate week);

    /** The reports there are to read, the latest week first. */
    @Query("""
            select r from WeeklyReport r
            where r.userId = :userId and r.contents is not null and r.week < :before
            order by r.week desc
            """)
    List<WeeklyReport> findWritten(UUID userId, LocalDate before, Limit limit);

    /** The week that is next to have a report. */
    Optional<WeeklyReport> findFirstByUserIdAndStartsAtIsNullOrderByWeek(UUID userId);

    @Modifying
    @Query("delete from WeeklyReport r where r.userId = :userId")
    void deleteByUserId(UUID userId);
}
