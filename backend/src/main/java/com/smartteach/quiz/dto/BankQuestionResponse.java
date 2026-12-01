package com.smartteach.quiz.dto;

/**
 * A question found in the teacher's bank, with the quiz it comes from. {@code question} has the same
 * shape as in a quiz, so the client can copy it into another quiz as it is.
 */
public record BankQuestionResponse(Long id, Long quizId, String quizTitle, QuestionResponse question) {
}
