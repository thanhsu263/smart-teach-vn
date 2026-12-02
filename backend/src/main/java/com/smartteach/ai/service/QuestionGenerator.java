package com.smartteach.ai.service;

import com.smartteach.quiz.dto.QuestionRequest;
import com.smartteach.quiz.entity.QuestionKind;
import java.util.List;
import java.util.Set;

/**
 * Writes draft questions from teaching material. One implementation per AI provider, chosen by
 * {@code app.ai.provider}; the rest of the app only knows this interface.
 *
 * <p>The result is untrusted: drafts may break the quiz rules, and {@link GenerationService}
 * checks every one of them before a teacher sees it.
 */
public interface QuestionGenerator {

    /**
     * @throws GenerationFailedException when the provider answered but gave no usable result
     *     (refusal, cut-off output); other runtime exceptions mean the call itself failed
     */
    List<QuestionRequest> generate(SourceMaterial source, int count, Set<QuestionKind> kinds);
}
