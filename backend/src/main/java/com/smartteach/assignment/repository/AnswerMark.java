package com.smartteach.assignment.repository;

/** One row of {@link AttemptAnswerRepository#findMarks}: whether a student got a question right. */
public record AnswerMark(Long studentId, int position, Boolean correct) {
}
