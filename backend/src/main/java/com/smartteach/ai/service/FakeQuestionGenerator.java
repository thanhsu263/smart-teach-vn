package com.smartteach.ai.service;

import com.smartteach.quiz.dto.OptionRequest;
import com.smartteach.quiz.dto.QuestionRequest;
import com.smartteach.quiz.entity.QuestionKind;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Stand-in for tests, CI and local UI work: no network, no API key, same answer every time. It
 * builds questions from the sentences of the text and always adds one broken question (two
 * correct answers on a single-choice question), so the "dropped" path can be seen too. Text
 * containing {@value #FAIL_MARKER} makes it fail.
 */
@Component
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "fake")
public class FakeQuestionGenerator implements QuestionGenerator {

    static final String FAIL_MARKER = "#fail";

    @Override
    public List<QuestionRequest> generate(SourceMaterial source, int count, Set<QuestionKind> kinds) {
        if (!source.isPdf() && source.text().contains(FAIL_MARKER)) {
            throw new GenerationFailedException("Fake generator asked to fail");
        }
        List<String> sentences = source.isPdf()
                ? List.of("Nội dung tài liệu PDF")
                : Arrays.stream(source.text().split("[.!?\\n]+"))
                        .map(String::strip)
                        .filter(s -> s.length() >= 10)
                        .map(s -> s.length() > 200 ? s.substring(0, 200) : s)
                        .toList();
        if (sentences.isEmpty()) {
            sentences = List.of("Nội dung tài liệu");
        }
        List<QuestionKind> order = kinds.stream().sorted().toList();
        List<QuestionRequest> drafts = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            drafts.add(question(order.get(i % order.size()), i + 1, sentences.get(i % sentences.size())));
        }
        drafts.add(new QuestionRequest(QuestionKind.SINGLE, "Câu lỗi: hai đáp án đúng", null, null,
                List.of(new OptionRequest("A", true), new OptionRequest("B", true)), null, null));
        return drafts;
    }

    private static QuestionRequest question(QuestionKind kind, int number, String sentence) {
        String quote = "\"" + sentence + "\"";
        return switch (kind) {
            case SINGLE -> new QuestionRequest(kind, "Câu " + number + ": nhận định nào đúng với " + quote + "?",
                    null, null, List.of(
                            new OptionRequest("Đúng như tài liệu", true),
                            new OptionRequest("Ngược với tài liệu", false),
                            new OptionRequest("Tài liệu không nhắc tới", false),
                            new OptionRequest("Không xác định được", false)), null, null);
            case MULTI -> new QuestionRequest(kind, "Câu " + number + " (nhiều đáp án): " + quote,
                    null, null, List.of(
                            new OptionRequest("Có trong tài liệu", true),
                            new OptionRequest("Được tài liệu nêu rõ", true),
                            new OptionRequest("Trái với tài liệu", false)), null, null);
            case TRUE_FALSE -> new QuestionRequest(kind, "Câu " + number + ": " + quote, null, null,
                    List.of(new OptionRequest("Đúng", true), new OptionRequest("Sai", false)), null, null);
            case SHORT_TEXT -> new QuestionRequest(kind, "Câu " + number + ": từ đầu tiên của " + quote + " là gì?",
                    null, true, null, List.of(sentence.split("\\s+")[0]), null);
            case ESSAY -> new QuestionRequest(kind, "Câu " + number + ": trình bày ý chính của " + quote,
                    null, null, null, null, null);
        };
    }
}
