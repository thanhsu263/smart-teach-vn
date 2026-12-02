package com.smartteach.assignment.service;

import com.smartteach.assignment.dto.AttemptReviewResponse;
import com.smartteach.assignment.dto.AttemptReviewResponse.FileLink;
import com.smartteach.assignment.dto.AttemptReviewResponse.ReviewQuestion;
import com.smartteach.assignment.dto.ReviewRequest;
import com.smartteach.assignment.entity.Assignment;
import com.smartteach.assignment.entity.Attempt;
import com.smartteach.assignment.entity.AttemptAnswer;
import com.smartteach.assignment.entity.AttemptFile;
import com.smartteach.assignment.entity.AttemptStatus;
import com.smartteach.assignment.repository.AttemptAnswerRepository;
import com.smartteach.assignment.repository.AttemptRepository;
import com.smartteach.classroom.service.StudentService;
import com.smartteach.common.exception.ApiException;
import com.smartteach.quiz.dto.QuestionResponse;
import com.smartteach.quiz.entity.QuestionKind;
import com.smartteach.quiz.service.Grading;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The teacher reads a handed-in attempt and marks each essay right or wrong, with an optional
 * comment. When the last essay is marked the attempt gets its score, the same way as an attempt
 * without essays. A mark can be changed later; the score is then computed again.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ReviewService {

    private final AssignmentService assignmentService;
    private final AttemptRepository attemptRepository;
    private final AttemptAnswerRepository answerRepository;
    private final AttemptFileService fileService;
    private final StudentService studentService;
    private final QuizSnapshots snapshots;

    @Transactional(readOnly = true)
    public AttemptReviewResponse review(Long ownerId, Long assignmentId, Long attemptId) {
        Assignment assignment = assignmentService.findOwned(ownerId, assignmentId);
        return toResponse(assignment, findHandedIn(assignment, attemptId));
    }

    public AttemptReviewResponse grade(Long ownerId, Long assignmentId, Long attemptId, int position,
                                       ReviewRequest request) {
        Assignment assignment = assignmentService.findOwned(ownerId, assignmentId);
        Attempt attempt = findHandedIn(assignment, attemptId);
        List<QuestionResponse> questions = snapshots.read(assignment.getQuizSnapshot()).questions();
        if (position < 0 || position >= questions.size() || questions.get(position).kind() != QuestionKind.ESSAY) {
            throw ApiException.badRequest("Only essay questions are graded by hand");
        }
        AttemptAnswer answer = answerRepository.findByAttemptIdAndPosition(attemptId, position)
                .orElseThrow(() -> ApiException.badRequest("The student did not answer this question"));
        answer.setCorrect(request.correct());
        String feedback = request.feedback() == null ? null : request.feedback().strip();
        answer.setFeedback(feedback == null || feedback.isEmpty() ? null : feedback);

        List<AttemptAnswer> answers = answerRepository.findByAttemptIdOrderByPosition(attemptId);
        if (answers.stream().noneMatch(a -> a.getCorrect() == null)) {
            int correct = (int) answers.stream().filter(a -> Boolean.TRUE.equals(a.getCorrect())).count();
            attempt.setStatus(AttemptStatus.SUBMITTED);
            attempt.setCorrectCount(correct);
            attempt.setScore(Grading.score(correct, attempt.getQuestionTotal()));
        }
        return toResponse(assignment, attempt);
    }

    /** Another assignment's attempt, or one still in progress, is a 404 like a missing one. */
    private Attempt findHandedIn(Assignment assignment, Long attemptId) {
        return attemptRepository.findById(attemptId)
                .filter(a -> a.getAssignmentId().equals(assignment.getId()))
                .filter(a -> a.getStatus().isHandedIn())
                .orElseThrow(() -> ApiException.notFound("Attempt not found"));
    }

    private AttemptReviewResponse toResponse(Assignment assignment, Attempt attempt) {
        Map<Integer, AttemptAnswer> answers = answerRepository.findByAttemptIdOrderByPosition(attempt.getId())
                .stream().collect(Collectors.toMap(AttemptAnswer::getPosition, Function.identity()));
        Map<Integer, List<AttemptFile>> files = fileService.files(attempt.getId()).stream()
                .collect(Collectors.groupingBy(AttemptFile::getPosition));
        List<ReviewQuestion> questions = new ArrayList<>();
        for (QuestionResponse q : snapshots.read(assignment.getQuizSnapshot()).questions()) {
            AttemptAnswer answer = answers.get(q.position());
            List<FileLink> links = files.getOrDefault(q.position(), List.of()).stream()
                    .map(f -> new FileLink(f.getId(), f.getFileName(), f.getContentType(), f.getSizeBytes(),
                            fileService.downloadUrl(f)))
                    .toList();
            questions.add(new ReviewQuestion(q.position(), q.kind(), q.prompt(), q.options(), q.acceptedAnswers(),
                    answer == null ? null : snapshots.readAnswer(answer.getAnswer()),
                    answer == null ? Boolean.FALSE : answer.getCorrect(),
                    answer == null ? null : answer.getFeedback(), links));
        }
        return new AttemptReviewResponse(attempt.getId(), assignment.getId(),
                studentService.findName(attempt.getStudentId()).orElse(""), attempt.getStatus(),
                attempt.getSubmittedAt(), attempt.getScore(), attempt.getCorrectCount(), attempt.getQuestionTotal(),
                attempt.getTabLeaves(), questions);
    }
}
