package com.smartteach.assignment.dto;

import tools.jackson.databind.JsonNode;

/**
 * An option id ({@code 1}) for single / true_false, a list of ids ({@code [0, 2]}) for multi, a
 * string for short_text and essay. {@code null} clears the saved answer. Option ids are the
 * {@code options[].id} of the attempt view, not the order in which the options are shown.
 */
public record AnswerRequest(JsonNode answer) {
}
