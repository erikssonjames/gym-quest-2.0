package com.heroweight.social.report;

import com.heroweight.social.ReportSubject;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ReportRepository extends JpaRepository<Report, UUID> {

    Optional<Report> findByReporterIdAndSubjectKindAndSubjectId(
            UUID reporterId, ReportSubject subjectKind, UUID subjectId);

    List<Report> findBySubjectKindAndSubjectIdAndStatus(ReportSubject subjectKind, UUID subjectId, ReportStatus status);

    /** The reports of a post or a comment, whatever became of them. */
    List<Report> findBySubjectIdAndSubjectKindIn(UUID subjectId, List<ReportSubject> subjectKinds);

    long countByReporterIdAndCreatedAtAfter(UUID reporterId, Instant after);

    @Modifying
    @Query("delete from Report r where r.reporterId = :userId or r.reportedUserId = :userId")
    void deleteAllOf(UUID userId);
}
