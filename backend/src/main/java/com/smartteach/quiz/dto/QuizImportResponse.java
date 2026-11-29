package com.smartteach.quiz.dto;

import java.util.List;

/** The questions read from the file. {@code quizId} is the new quiz, or null with {@code dryRun}. */
public record QuizImportResponse(boolean dryRun, String title, List<QuestionRequest> questions, Long quizId) {
}
