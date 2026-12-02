package com.smartteach.quiz.service;

import static com.smartteach.common.spreadsheet.TestWorkbooks.xlsx;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.smartteach.common.exception.ApiException;
import com.smartteach.common.spreadsheet.ImportFailedException;
import com.smartteach.common.spreadsheet.RowError;
import com.smartteach.common.spreadsheet.TestWorkbooks;
import com.smartteach.quiz.dto.OptionRequest;
import com.smartteach.quiz.dto.QuestionRequest;
import com.smartteach.quiz.dto.QuizImportResponse;
import com.smartteach.quiz.dto.QuizRequest;
import com.smartteach.quiz.dto.QuizResponse;
import com.smartteach.quiz.entity.QuestionKind;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class QuizImportServiceTest {

    private static final String[] HEADER = {"Loại", "Câu hỏi", "A", "B", "C", "D", "E", "F", "Đúng", "Giây", "Bỏ dấu"};

    private final ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();
    private final QuizService quizService = mock(QuizService.class);
    private final QuizImportService service = new QuizImportService(quizService, validatorFactory.getValidator());

    @AfterEach
    void closeValidator() {
        validatorFactory.close();
    }

    @Test
    void theTemplateInDocsBecomesAQuiz() {
        when(quizService.create(eq(1L), any())).thenReturn(new QuizResponse(7L, 0, "x", null, null, List.of()));

        QuizImportResponse response = service.importFile(1L, TestWorkbooks.template("quiz-template.xlsx"),
                null, "Địa lý 10.xlsx", false);

        assertThat(response.quizId()).isEqualTo(7L);
        assertThat(response.title()).isEqualTo("Địa lý 10");
        ArgumentCaptor<QuizRequest> saved = ArgumentCaptor.forClass(QuizRequest.class);
        verify(quizService).create(eq(1L), saved.capture());
        List<QuestionRequest> questions = saved.getValue().questions();
        assertThat(questions).extracting(QuestionRequest::kind).containsExactly(
                QuestionKind.SINGLE, QuestionKind.MULTI, QuestionKind.TRUE_FALSE, QuestionKind.SHORT_TEXT);
        assertThat(questions.get(0).options()).extracting(OptionRequest::correct)
                .containsExactly(true, false, false, false);
        assertThat(questions.get(1).options()).extracting(OptionRequest::correct)
                .containsExactly(true, false, true, false);
        assertThat(questions.get(1).timeLimitSeconds()).isEqualTo(30);
        assertThat(questions.get(3).acceptedAnswers()).containsExactly("Nguyễn Du");
        assertThat(questions.get(3).ignoreDiacritics()).isTrue();
    }

    @Test
    void dryRunReadsTheQuestionsWithoutSaving() {
        byte[] file = xlsx(HEADER, new String[] {"SINGLE", "1 + 1 = ?", "2", "3", null, null, null, null, " b ", null});

        QuizImportResponse response = service.importFile(1L, file, "  Toán  ", "ignored.xlsx", true);

        assertThat(response.dryRun()).isTrue();
        assertThat(response.quizId()).isNull();
        assertThat(response.title()).isEqualTo("Toán");
        assertThat(response.questions().getFirst().options()).extracting(OptionRequest::correct)
                .containsExactly(false, true);
        assertThat(response.questions().getFirst().timeLimitSeconds()).isEqualTo(QuestionRequest.DEFAULT_TIME_LIMIT);
        verifyNoInteractions(quizService);
    }

    @Test
    void everyWrongRowIsReportedAndNothingIsSaved() {
        byte[] file = xlsx(HEADER,
                new String[] {"poem", "Câu 1", "a", "b", null, null, null, null, "A"},
                new String[] {"single", "Câu 2", "a", null, "c", null, null, null, "A"},
                new String[] {"single", "Câu 3", "a", "b", null, null, null, null, "C"},
                new String[] {"single", "Câu 4", "a", "b", null, null, null, null, "A", "15"},
                new String[] {"multi", "Câu 5", "a", "b", null, null, null, null, "A,Z"},
                new String[] {"single", "Câu 6", "a", "b", null, null, null, null, "A,B"},
                new String[] {"short_text", "Câu 7", "Hà Nội", null, null, null, null, null, "A"},
                new String[] {"single", "Câu 8", "a", "b", null, null, null, null, "A", "nửa phút", "maybe"},
                new String[] {"true_false", "", "Đúng", "Sai", null, null, null, null, "A"},
                new String[] {"single", "Câu 10", "a", "b", null, null, null, null, ""},
                new String[] {"essay", "Câu 11", "a", null, null, null, null, null, null});

        assertThatThrownBy(() -> service.importFile(1L, file, "Quiz", null, false))
                .isInstanceOfSatisfying(ImportFailedException.class, e -> assertThat(e.getErrors())
                        .extracting(RowError::row, RowError::field)
                        .containsExactly(
                                tuple(2, "kind"),
                                tuple(3, "options"),
                                tuple(4, "correct"),
                                tuple(5, "timeLimitSeconds"),
                                tuple(6, "correct"),
                                tuple(7, "options"),
                                tuple(8, "correct"),
                                tuple(9, "timeLimitSeconds"),
                                tuple(9, "ignoreDiacritics"),
                                tuple(10, "prompt"),
                                tuple(11, "correct"),
                                tuple(12, "options")));
        verifyNoInteractions(quizService);
    }

    @Test
    void fileThatIsNotTheTemplateIsRefused() {
        assertThatThrownBy(() -> service.importFile(1L, xlsx(new String[] {"Câu hỏi", "Đáp án"}), null, null, true))
                .isInstanceOf(ApiException.class).hasMessageContaining("quiz template");
        assertThatThrownBy(() -> service.importFile(1L, xlsx(HEADER), null, null, true))
                .isInstanceOf(ApiException.class).hasMessageContaining("no questions");
        // CSV is only accepted for student lists.
        byte[] csv = "Loại,Câu hỏi\nsingle,?".getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> service.importFile(1L, csv, null, null, true))
                .isInstanceOf(ApiException.class).hasMessageContaining("Not an Excel");
    }

    @Test
    void moreThan50QuestionsIsRefused() {
        String[][] rows = new String[QuizImportService.MAX_QUESTIONS + 2][];
        rows[0] = HEADER;
        for (int i = 1; i < rows.length; i++) {
            rows[i] = new String[] {"true_false", "Câu " + i, "Đúng", "Sai", null, null, null, null, "A"};
        }

        assertThatThrownBy(() -> service.importFile(1L, xlsx(rows), null, null, true))
                .isInstanceOf(ApiException.class).hasMessageContaining("more than 51 filled rows");
    }

    @Test
    void titleFallsBackToADefaultAndIsCut() {
        byte[] file = xlsx(HEADER, new String[] {"true_false", "?", "Đúng", "Sai", null, null, null, null, "A"});

        assertThat(service.importFile(1L, file, null, null, true).title()).isEqualTo("Imported quiz");
        assertThat(service.importFile(1L, file, "t".repeat(150), null, true).title()).hasSize(100);
    }
}
