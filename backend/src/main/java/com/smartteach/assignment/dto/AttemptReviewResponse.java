package com.smartteach.assignment.dto;

import com.smartteach.assignment.entity.AttemptStatus;
import com.smartteach.quiz.dto.OptionResponse;
import com.smartteach.quiz.entity.QuestionKind;
import java.time.Instant;
import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * One handed-in attempt as the teacher grades it, questions in quiz order. {@code correct} is null
 * for an essay that is not graded yet. Download links expire after a few minutes.
 */
public record AttemptReviewResponse(Long attemptId, Long assignmentId, String studentName, AttemptStatus status,
                                    Instant submittedAt, Integer score, Integer correctCount, Integer questionTotal,
                                    int tabLeaves, List<ReviewQuestion> questions) {

    public record ReviewQuestion(int position, QuestionKind kind, String prompt, List<OptionResponse> options,
                                 List<String> acceptedAnswers, JsonNode answer, Boolean correct, String feedback,
                                 List<FileLink> files) {
    }

    public record FileLink(Long id, String fileName, String contentType, long sizeBytes, String downloadUrl) {
    }
}
