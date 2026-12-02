package com.smartteach.quiz.service;

import com.smartteach.common.dto.PageResponse;
import com.smartteach.common.exception.ApiException;
import com.smartteach.quiz.dto.BankQuestionResponse;
import com.smartteach.quiz.dto.TagCountResponse;
import com.smartteach.quiz.entity.Question;
import com.smartteach.quiz.entity.QuestionKind;
import com.smartteach.quiz.entity.Quiz;
import com.smartteach.quiz.mapper.QuizMapper;
import com.smartteach.quiz.repository.QuestionRepository;
import com.smartteach.quiz.repository.QuestionSearchRepository;
import com.smartteach.quiz.repository.QuizRepository;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The question bank is every question in the teacher's quizzes. Adding a question from the bank
 * copies it into the quiz being edited (the client sends it back with the quiz), so editing it
 * there never changes the quiz it came from.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QuestionBankService {

    static final int MAX_TEXT_LENGTH = 100;
    static final int MAX_TAGS_LISTED = 50;

    private final QuestionSearchRepository searchRepository;
    private final QuestionRepository questionRepository;
    private final QuizRepository quizRepository;
    private final QuizMapper mapper;

    /** Every filter is optional; blank values count as not given. */
    public PageResponse<BankQuestionResponse> search(Long ownerId, String text, String kind, String tag,
                                                     Pageable pageable) {
        String searchText = blankToNull(text);
        if (searchText != null && searchText.length() > MAX_TEXT_LENGTH) {
            throw ApiException.badRequest("Search text can have at most " + MAX_TEXT_LENGTH + " characters");
        }
        String tagFilter = tag == null || tag.isBlank() ? null : Tags.normalize(tag);
        Page<Long> ids = searchRepository.search(ownerId, searchText, kindValue(kind), tagFilter, pageable);
        return new PageResponse<>(load(ids.getContent()), ids.getNumber(), ids.getSize(),
                ids.getTotalElements(), ids.getTotalPages());
    }

    public List<TagCountResponse> tags(Long ownerId) {
        return searchRepository.tagCounts(ownerId, MAX_TAGS_LISTED);
    }

    /** Three queries for the whole page (questions + options, accepted answers, quiz titles). */
    private List<BankQuestionResponse> load(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, Question> questions = questionRepository.findWithOptionsByIds(ids).stream()
                .collect(Collectors.toMap(Question::getId, Function.identity()));
        questionRepository.fetchAcceptedAnswersByIds(ids);
        List<Long> quizIds = questions.values().stream().map(Question::getQuizId).distinct().toList();
        Map<Long, String> titles = quizRepository.findAllById(quizIds).stream()
                .collect(Collectors.toMap(Quiz::getId, Quiz::getTitle));
        // Keep the search order. A question can disappear between the two queries when its quiz is
        // saved at that moment (saving replaces the questions); it is then left out of this page.
        return ids.stream()
                .map(questions::get)
                .filter(Objects::nonNull)
                .map(q -> new BankQuestionResponse(q.getId(), q.getQuizId(), titles.get(q.getQuizId()),
                        mapper.toResponse(q)))
                .toList();
    }

    private static String kindValue(String kind) {
        if (kind == null || kind.isBlank()) {
            return null;
        }
        try {
            return QuestionKind.fromValue(kind).getValue();
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("kind must be one of single, true_false, multi, short_text, essay");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
