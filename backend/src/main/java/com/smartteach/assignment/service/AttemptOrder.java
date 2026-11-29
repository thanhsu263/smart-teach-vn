package com.smartteach.assignment.service;

import com.smartteach.assignment.dto.AttemptView.PublicOption;
import com.smartteach.assignment.dto.AttemptView.PublicQuestion;
import com.smartteach.quiz.dto.QuestionResponse;
import com.smartteach.quiz.entity.QuestionKind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * The order in which one student sees the questions and their options. It is not stored: it is
 * worked out again from the attempt's seed on every request, so reopening the attempt (or another
 * device) shows the same order. Answers always refer to the original question position and option
 * index (their ids in the snapshot), so grading and the teacher's statistics ignore the order.
 */
final class AttemptOrder {

    private AttemptOrder() {
    }

    /** Questions in this attempt's order, options shuffled too, without the correct answers. */
    static List<PublicQuestion> publicQuestions(List<QuestionResponse> questions, Long seed) {
        Random random = seed == null ? null : new Random(seed);
        List<PublicQuestion> result = new ArrayList<>();
        for (int index : permutation(questions.size(), random)) {
            QuestionResponse q = questions.get(index);
            // "Đúng / Sai" stays in that order: swapping it only confuses, it hides nothing.
            Random optionRandom = q.kind() == QuestionKind.TRUE_FALSE ? null : random;
            List<PublicOption> options = permutation(q.options().size(), optionRandom).stream()
                    .map(i -> new PublicOption(i, q.options().get(i).label()))
                    .toList();
            result.add(new PublicQuestion(q.position(), q.kind(), q.prompt(), options));
        }
        return result;
    }

    /**
     * Question indexes in this attempt's order. The question order is drawn first from the seed,
     * so this is the same order as {@link #publicQuestions}.
     */
    static List<Integer> questionOrder(int size, Long seed) {
        return permutation(size, seed == null ? null : new Random(seed));
    }

    /**
     * 0..size-1, shuffled when {@code random} is given. {@link Random} with a seed is specified to
     * give the same numbers on every Java version, so an order never changes after an upgrade.
     */
    private static List<Integer> permutation(int size, Random random) {
        List<Integer> order = new ArrayList<>(IntStream.range(0, size).boxed().toList());
        if (random != null) {
            // Fisher-Yates, written out instead of Collections.shuffle, whose exact steps are not specified.
            for (int i = size - 1; i > 0; i--) {
                Collections.swap(order, i, random.nextInt(i + 1));
            }
        }
        return order;
    }
}
