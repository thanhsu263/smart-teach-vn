package com.smartteach.assignment.dto;

import com.smartteach.assignment.entity.AttemptStatus;
import com.smartteach.assignment.entity.RevealPolicy;
import com.smartteach.quiz.entity.QuestionKind;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * What a student sees while answering: the questions without the correct answers, in this
 * attempt's shuffled order, and their saved answers (keyed by question position).
 *
 * <p>{@code timeUpAt} is when the server stops accepting answers because of the time limit (null
 * without one). {@code serverTime} lets the browser count down against the server clock instead
 * of its own, which the student can change.
 *
 * <p>{@code files} are the checked files attached to essay answers; {@code fileUploadEnabled} is
 * false when no bucket is configured (the essay can still be typed).
 */
public record AttemptView(Long attemptId, String assignmentTitle, String description, String studentName,
                          AttemptStatus status, boolean open, Instant dueAt, RevealPolicy revealPolicy,
                          Integer timeLimitMinutes, Instant timeUpAt, Instant serverTime,
                          List<PublicQuestion> questions, Map<Integer, JsonNode> answers,
                          boolean fileUploadEnabled, List<AttemptFileResponse> files) {

    /** {@code position} is the question id that answers are saved under; it is not the display number. */
    public record PublicQuestion(int position, QuestionKind kind, String prompt, List<PublicOption> options) {
    }

    /** {@code id} is the option's index in the quiz; answers send ids, never the display order. */
    public record PublicOption(int id, String label) {
    }
}
