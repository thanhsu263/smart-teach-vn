package com.smartteach.assignment.repository;

import com.smartteach.assignment.entity.AttemptFile;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AttemptFileRepository extends JpaRepository<AttemptFile, Long> {

    List<AttemptFile> findByAttemptIdAndUploadedTrueOrderById(Long attemptId);

    /** Finished and unfinished uploads both count, so a student cannot start many uploads at once. */
    long countByAttemptIdAndPosition(Long attemptId, int position);

    boolean existsByAttemptIdAndPositionAndUploadedTrue(Long attemptId, int position);

    /**
     * Files whose attempt was deleted, and uploads never finished (the tab was closed before the
     * check). Read in batches: each one needs a call to the bucket before its row can go.
     */
    @Query("""
            select f from AttemptFile f
            where f.attemptId is null or (f.uploaded = false and f.createdAt < :abandonedBefore)
            order by f.id""")
    List<AttemptFile> findToDelete(Instant abandonedBefore, Limit limit);
}
