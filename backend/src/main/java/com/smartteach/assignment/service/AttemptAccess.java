package com.smartteach.assignment.service;

import com.smartteach.assignment.entity.Assignment;
import com.smartteach.assignment.entity.AssignmentStatus;
import com.smartteach.assignment.entity.Attempt;
import com.smartteach.assignment.entity.AttemptStatus;
import com.smartteach.assignment.repository.AssignmentRepository;
import com.smartteach.assignment.repository.AttemptRepository;
import com.smartteach.common.exception.ApiException;
import com.smartteach.common.security.Hashing;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The checks every student call starts with: whose attempt is it, and may it still change. */
@Component
@RequiredArgsConstructor
public class AttemptAccess {

    /**
     * An autosave sent in the last second still arrives a moment after the limit; answers are
     * accepted this much longer so a slow network does not lose them.
     */
    static final Duration TIME_UP_GRACE = Duration.ofSeconds(5);

    private final AttemptRepository attemptRepository;
    private final AssignmentRepository assignmentRepository;
    private final Clock clock;

    /**
     * The token must belong to this attempt and still be valid. Any mismatch is a 404 rather than
     * a 401/403, so the response does not tell whether the attempt exists.
     */
    public Attempt find(Long attemptId, String token) {
        if (token == null || token.isBlank()) {
            throw attemptNotFound();
        }
        return attemptRepository.findByTokenHash(Hashing.sha256Hex(token.strip()))
                .filter(a -> a.getId().equals(attemptId))
                .filter(a -> a.getStatus() != AttemptStatus.INVALIDATED)
                .filter(a -> a.getTokenExpiresAt() != null && a.getTokenExpiresAt().isAfter(clock.instant()))
                .orElseThrow(AttemptAccess::attemptNotFound);
    }

    public Assignment assignmentOf(Attempt attempt) {
        return assignmentRepository.findById(attempt.getAssignmentId()).orElseThrow(AttemptAccess::attemptNotFound);
    }

    /** Answers (and files) can change only while the attempt is in progress and time is left. */
    public static void checkCanAnswer(Attempt attempt, Assignment assignment, Instant now) {
        if (attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
            throw ApiException.conflict("The attempt has already been submitted");
        }
        // Only the server clock counts; the countdown in the browser is just a display.
        Instant timeUpAt = assignment.timeUpAt(attempt.getStartedAt());
        if (timeUpAt != null && now.isAfter(timeUpAt.plus(TIME_UP_GRACE))) {
            throw ApiException.conflict("The time limit is over");
        }
        if (!assignment.isOpen(now)) {
            throw notOpen(assignment, now);
        }
    }

    static ApiException notOpen(Assignment assignment, Instant now) {
        if (assignment.getOpensAt() != null && assignment.getOpensAt().isAfter(now)
                && assignment.getStatus() == AssignmentStatus.PUBLISHED) {
            return ApiException.conflict("The assignment is not open yet");
        }
        return ApiException.conflict("The assignment is closed");
    }

    static ApiException attemptNotFound() {
        return ApiException.notFound("Attempt not found");
    }
}
