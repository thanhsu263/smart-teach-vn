package com.smartteach.ai.dto;

import java.util.List;

/** A draft that broke the quiz rules and was dropped; {@code index} is its place in the AI's answer. */
public record RejectedQuestion(int index, String prompt, List<String> reasons) {
}
