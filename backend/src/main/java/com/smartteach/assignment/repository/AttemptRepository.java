package com.smartteach.assignment.repository;

import com.smartteach.assignment.entity.Attempt;
import com.smartteach.assignment.entity.AttemptStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface AttemptRepository extends JpaRepository<Attempt, Long> {

    Optional<Attempt> findByTokenHash(String tokenHash);

    /** The student's current attempt: in progress or submitted (invalidated ones are ignored). */
    Optional<Attempt> findFirstByAssignmentIdAndStudentIdAndStatusNotOrderByStartedAtDescIdDesc(
            Long assignmentId, Long studentId, AttemptStatus status);

    List<Attempt> findByAssignmentIdAndStatusNot(Long assignmentId, AttemptStatus status);

    List<Attempt> findByAssignmentIdAndStatus(Long assignmentId, AttemptStatus status);

    long countByAssignmentIdAndStatus(Long assignmentId, AttemptStatus status);

    /** Submitted attempts with an essay the teacher has not graded yet, over all their assignments. */
    @Query(value = """
            SELECT count(*) FROM attempts t JOIN assignments a ON a.id = t.assignment_id
            WHERE a.owner_id = :ownerId AND t.status = 'pending_review'""", nativeQuery = true)
    long countPendingReview(Long ownerId);

    /** In progress, with a time limit that ran out before {@code cutoff}. */
    @Query(value = """
            SELECT t.* FROM attempts t JOIN assignments a ON a.id = t.assignment_id
            WHERE t.status = 'in_progress' AND a.time_limit_minutes IS NOT NULL
              AND t.started_at + a.time_limit_minutes * INTERVAL '1 minute' < :cutoff""", nativeQuery = true)
    List<Attempt> findTimedOut(Instant cutoff);

    /** In SQL, not read-modify-write in Java, so concurrent reports never overwrite each other. */
    @Modifying
    @Query(value = "UPDATE attempts SET tab_leaves = tab_leaves + 1 WHERE id = :id AND tab_leaves < :max",
            nativeQuery = true)
    int addTabLeave(Long id, int max);

    /** Answers go with them (ON DELETE CASCADE). */
    @Modifying
    @Transactional
    @Query(value = "DELETE FROM attempts WHERE started_at < :cutoff", nativeQuery = true)
    int deleteStartedBefore(Instant cutoff);
}
