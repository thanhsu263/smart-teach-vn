package com.smartteach.ai.dto;

import com.smartteach.quiz.entity.QuestionKind;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Set;

/** Pasted teaching material. Leaving {@code kinds} empty means every auto-graded kind. */
public record TextGenerationRequest(
        @NotBlank @Size(min = 100, max = 30_000, message = "Paste between 100 and 30000 characters") String text,
        @Min(1) @Max(20) int count,
        Set<QuestionKind> kinds) {
}
