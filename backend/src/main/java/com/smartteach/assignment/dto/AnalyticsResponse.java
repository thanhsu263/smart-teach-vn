package com.smartteach.assignment.dto;

import java.time.Instant;
import java.util.List;

/**
 * {@code submittedCount} counts every handed-in attempt, {@code pendingReviewCount} the part of
 * them whose essays are not graded yet. Scores and correct rates come from graded attempts only;
 * {@code averageScore} is null while there are none.
 */
public record AnalyticsResponse(int studentCount, int submittedCount, int pendingReviewCount, int inProgressCount,
                                Double averageScore,
                                List<QuestionStats> questions, List<StudentProgress> students) {

    public record QuestionStats(int position, String prompt, int answered, int correct, Double correctRate) {
    }

    /**
     * {@code status} is not_started, in_progress, pending_review or submitted. {@code tabLeaves} is
     * how often the student left the tab; it is only shown, never used in the score. {@code attemptId}
     * opens the attempt for grading. Both are null when not started.
     */
    public record StudentProgress(Long studentId, Long attemptId, String name, String status, Integer score,
                                  Integer correctCount,
                                  Instant submittedAt, Integer tabLeaves) {
    }
}
