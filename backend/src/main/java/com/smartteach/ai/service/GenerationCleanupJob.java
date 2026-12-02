package com.smartteach.ai.service;

import com.smartteach.ai.repository.GenerationJobRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Drafts are only a step towards a saved quiz, so jobs are deleted after a week. The daily quota
 * only looks at today's jobs, so this does not affect it.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GenerationCleanupJob {

    static final Duration RETENTION = Duration.ofDays(7);

    private final GenerationJobRepository jobRepository;
    private final Clock clock;

    @Scheduled(cron = "${app.ai.cleanup-cron:0 30 3 * * *}", zone = "UTC")
    @SchedulerLock(name = "ai-generation-cleanup")
    public void deleteOldJobs() {
        Instant cutoff = clock.instant().minus(RETENTION);
        log.info("AI: deleted {} generation jobs created before {}", jobRepository.deleteCreatedBefore(cutoff), cutoff);
    }
}
