package com.smartteach.ai.repository;

import com.smartteach.ai.entity.GenerationJob;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface GenerationJobRepository extends JpaRepository<GenerationJob, Long> {

    Optional<GenerationJob> findByIdAndOwnerId(Long id, Long ownerId);

    long countByOwnerIdAndCreatedAtGreaterThanEqual(Long ownerId, Instant since);

    /** Jobs that were waiting or running when the server stopped will never finish. */
    @Transactional
    @Modifying
    @Query(value = """
            update generation_jobs set status = 'failed', error = :error, finished_at = :now
            where status in ('queued', 'running')""", nativeQuery = true)
    int failUnfinished(String error, Instant now);

    @Transactional
    @Modifying
    @Query("delete from GenerationJob j where j.createdAt < :cutoff")
    int deleteCreatedBefore(Instant cutoff);
}
