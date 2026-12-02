package com.smartteach.ai.dto;

import com.smartteach.ai.entity.GenerationStatus;
import com.smartteach.quiz.dto.QuestionRequest;
import java.time.Instant;
import java.util.List;

/**
 * {@code questions} are drafts in the same shape the quiz editor saves, so the frontend can put them
 * straight into a new quiz. Nothing is saved until the teacher does that.
 */
public record GenerationResponse(
        Long id,
        GenerationStatus status,
        String sourceKind,
        int questionCount,
        List<QuestionRequest> questions,
        List<RejectedQuestion> rejected,
        String error,
        Instant createdAt,
        Instant finishedAt) {
}
