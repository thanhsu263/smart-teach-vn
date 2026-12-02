package com.smartteach.ai.service;

import com.smartteach.quiz.dto.QuestionRequest;
import com.smartteach.quiz.dto.QuizRequest;
import com.smartteach.quiz.entity.QuestionKind;
import com.smartteach.quiz.service.QuizRules;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Checks an AI draft with exactly the rules a teacher's own question must pass: Bean Validation on
 * {@link QuestionRequest}, then {@link QuizRules} for the per-kind rules.
 */
@Component
@RequiredArgsConstructor
public class DraftValidator {

    private static final String PATH_PREFIX = "questions[0].";

    private final Validator validator;

    /** Returns the problems as "field: message"; empty when the draft can be used. */
    public List<String> problems(QuestionRequest draft, Set<QuestionKind> allowedKinds) {
        List<String> problems = new ArrayList<>();
        for (ConstraintViolation<QuestionRequest> violation : validator.validate(draft)) {
            problems.add(violation.getPropertyPath() + ": " + violation.getMessage());
        }
        // QuizRules assumes the basic checks passed (kind set, lists without nulls).
        if (!problems.isEmpty()) {
            return problems.stream().sorted().toList();
        }
        if (!allowedKinds.contains(draft.kind())) {
            problems.add("kind: " + draft.kind().getValue() + " was not asked for");
        }
        for (Map.Entry<String, String> error : QuizRules.check(new QuizRequest("draft", List.of(draft))).entrySet()) {
            problems.add(error.getKey().substring(PATH_PREFIX.length()) + ": " + error.getValue());
        }
        return problems;
    }
}
