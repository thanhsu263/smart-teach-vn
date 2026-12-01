package com.smartteach.assignment.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartteach.assignment.dto.AttemptView.PublicOption;
import com.smartteach.assignment.dto.AttemptView.PublicQuestion;
import com.smartteach.quiz.dto.OptionResponse;
import com.smartteach.quiz.dto.QuestionResponse;
import com.smartteach.quiz.entity.QuestionKind;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class AttemptOrderTest {

    private static final List<QuestionResponse> QUESTIONS = IntStream.range(0, 8)
            .mapToObj(i -> question(i, i == 1 ? QuestionKind.TRUE_FALSE : QuestionKind.SINGLE))
            .toList();

    @Test
    void sameSeedGivesSameOrder() {
        assertThat(AttemptOrder.publicQuestions(QUESTIONS, 42L)).isEqualTo(AttemptOrder.publicQuestions(QUESTIONS, 42L));
    }

    @Test
    void everyQuestionAndOptionIsShownOnceWithItsOwnId() {
        List<PublicQuestion> shown = AttemptOrder.publicQuestions(QUESTIONS, 7L);

        assertThat(shown).extracting(PublicQuestion::position).containsExactlyInAnyOrder(0, 1, 2, 3, 4, 5, 6, 7);
        for (PublicQuestion q : shown) {
            assertThat(q.options()).extracting(PublicOption::id).containsExactlyInAnyOrder(0, 1, 2, 3);
            for (PublicOption option : q.options()) {
                assertThat(option.label()).isEqualTo("Q" + q.position() + "-" + option.id());
            }
        }
    }

    @Test
    void questionOrderMatchesWhatTheStudentSaw() {
        for (long seed = 0; seed < 20; seed++) {
            List<Integer> shown = AttemptOrder.publicQuestions(QUESTIONS, seed).stream()
                    .map(PublicQuestion::position).toList();
            assertThat(AttemptOrder.questionOrder(QUESTIONS.size(), seed)).isEqualTo(shown);
        }
    }

    @Test
    void differentSeedsUsuallyGiveDifferentOrders() {
        long distinct = IntStream.range(0, 20)
                .mapToObj(seed -> AttemptOrder.questionOrder(QUESTIONS.size(), (long) seed))
                .distinct().count();
        assertThat(distinct).isGreaterThan(15);
    }

    @Test
    void trueFalseKeepsTrueThenFalse() {
        for (long seed = 0; seed < 20; seed++) {
            PublicQuestion trueFalse = AttemptOrder.publicQuestions(QUESTIONS, seed).stream()
                    .filter(q -> q.kind() == QuestionKind.TRUE_FALSE).findFirst().orElseThrow();
            assertThat(trueFalse.options()).extracting(PublicOption::id).containsExactly(0, 1, 2, 3);
        }
    }

    @Test
    void attemptsWithoutSeedKeepTheQuizOrder() {
        List<PublicQuestion> shown = AttemptOrder.publicQuestions(QUESTIONS, null);

        assertThat(shown).extracting(PublicQuestion::position).containsExactly(0, 1, 2, 3, 4, 5, 6, 7);
        assertThat(shown.getFirst().options()).extracting(PublicOption::id).containsExactly(0, 1, 2, 3);
        assertThat(AttemptOrder.questionOrder(3, null)).containsExactly(0, 1, 2);
    }

    private static QuestionResponse question(int position, QuestionKind kind) {
        List<OptionResponse> options = IntStream.range(0, 4)
                .mapToObj(i -> new OptionResponse("Q" + position + "-" + i, i == 0))
                .toList();
        return new QuestionResponse(position, kind, "Câu " + position, 30, false, options, List.of(), List.of());
    }
}
