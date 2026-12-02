package com.smartteach.quiz.service;

import com.smartteach.common.exception.ApiException;
import com.smartteach.common.spreadsheet.ImportFailedException;
import com.smartteach.common.spreadsheet.RowError;
import com.smartteach.common.spreadsheet.SheetRow;
import com.smartteach.common.spreadsheet.SpreadsheetReader;
import com.smartteach.quiz.dto.OptionRequest;
import com.smartteach.quiz.dto.QuestionRequest;
import com.smartteach.quiz.dto.QuizImportResponse;
import com.smartteach.quiz.dto.QuizRequest;
import com.smartteach.quiz.entity.QuestionKind;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Creates a quiz from the Excel template (docs/templates/quiz-template.xlsx), one question per
 * row. Every row is checked with the same rules as the quiz editor: Bean Validation on the DTOs
 * and {@link QuizRules}. Either the whole file is valid and the quiz is created, or nothing is.
 *
 * <p>Columns: kind, question, answers A-F, correct letters ("A" or "A,C"), time in seconds,
 * ignore diacritics. For short_text the accepted answers go in A-F and "correct" stays empty;
 * an essay row has only the kind and the question.
 */
@Service
@RequiredArgsConstructor
public class QuizImportService {

    static final int MAX_QUESTIONS = 50;
    private static final int KIND = 0;
    private static final int PROMPT = 1;
    private static final int FIRST_ANSWER = 2;
    private static final int ANSWER_COLUMNS = 6;
    private static final int CORRECT = FIRST_ANSWER + ANSWER_COLUMNS;
    private static final int TIME = CORRECT + 1;
    private static final int IGNORE_DIACRITICS = TIME + 1;
    private static final int MAX_TITLE_LENGTH = 100;
    private static final Set<String> YES = Set.of("x", "có", "yes", "true", "1");
    private static final Set<String> NO = Set.of("", "không", "no", "false", "0");

    private final QuizService quizService;
    private final Validator validator;

    /** {@code title} defaults to the file name without its extension. */
    public QuizImportResponse importFile(Long ownerId, byte[] content, String title, String fileName, boolean dryRun) {
        String quizTitle = title(title, fileName);
        List<SheetRow> rows = SpreadsheetReader.read(content, false, MAX_QUESTIONS + 1);
        if (rows.isEmpty() || !SpreadsheetReader.normalize(rows.getFirst().cell(KIND)).equals("loại")) {
            throw ApiException.badRequest("Use the quiz template: the first row must be its header (\"Loại\", \"Câu hỏi\", ...)");
        }
        if (rows.size() == 1) {
            throw ApiException.badRequest("The file has no questions");
        }

        List<QuestionRequest> questions = new ArrayList<>();
        List<Integer> rowNumbers = new ArrayList<>();
        List<RowError> errors = new ArrayList<>();
        for (SheetRow row : rows.subList(1, rows.size())) {
            QuestionRequest question = parse(row, errors);
            if (question == null) {
                continue;
            }
            questions.add(question);
            rowNumbers.add(row.number());
            for (ConstraintViolation<QuestionRequest> violation : validator.validate(question)) {
                errors.add(new RowError(row.number(), field(violation.getPropertyPath().toString()),
                        violation.getMessage()));
            }
        }
        // Keys look like "questions[3].options", where 3 is the 4th question that could be read.
        for (Map.Entry<String, String> error : QuizRules.check(new QuizRequest(quizTitle, questions)).entrySet()) {
            String key = error.getKey();
            int index = Integer.parseInt(key.substring(key.indexOf('[') + 1, key.indexOf(']')));
            errors.add(new RowError(rowNumbers.get(index), key.substring(key.indexOf('.') + 1), error.getValue()));
        }
        if (!errors.isEmpty()) {
            errors.sort(Comparator.comparingInt(RowError::row));
            throw new ImportFailedException(errors);
        }

        if (dryRun) {
            return new QuizImportResponse(true, quizTitle, questions, null);
        }
        Long quizId = quizService.create(ownerId, new QuizRequest(quizTitle, questions)).id();
        return new QuizImportResponse(false, quizTitle, questions, quizId);
    }

    /** Returns null when the row cannot become a question; the reasons are added to {@code errors}. */
    private static QuestionRequest parse(SheetRow row, List<RowError> errors) {
        int errorsBefore = errors.size();
        QuestionKind kind = null;
        try {
            kind = QuestionKind.fromValue(row.cell(KIND).toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            errors.add(error(row, "kind", "Use single, multi, true_false, short_text or essay"));
        }

        List<String> answers = new ArrayList<>();
        boolean gap = false;
        for (int i = FIRST_ANSWER; i < FIRST_ANSWER + ANSWER_COLUMNS; i++) {
            String value = row.cell(i);
            if (value.isEmpty()) {
                gap = true;
            } else if (gap) {
                errors.add(error(row, "options", "Fill the answers from column A without empty columns in between"));
                break;
            } else {
                answers.add(value);
            }
        }

        Integer time = null;
        if (!row.cell(TIME).isEmpty()) {
            try {
                time = Integer.valueOf(row.cell(TIME));
            } catch (NumberFormatException e) {
                errors.add(error(row, "timeLimitSeconds", "Must be a whole number of seconds"));
            }
        }

        String ignore = SpreadsheetReader.normalize(row.cell(IGNORE_DIACRITICS));
        if (!YES.contains(ignore) && !NO.contains(ignore)) {
            errors.add(error(row, "ignoreDiacritics", "Write x to ignore diacritics, or leave it empty"));
        }

        List<OptionRequest> options = new ArrayList<>();
        List<String> accepted = List.of();
        if (kind == QuestionKind.SHORT_TEXT) {
            accepted = answers;
            if (!row.cell(CORRECT).isEmpty()) {
                errors.add(error(row, "correct", "Leave empty for short_text; the accepted answers go in columns A-F"));
            }
        } else if (kind == QuestionKind.ESSAY) {
            if (!answers.isEmpty() || !row.cell(CORRECT).isEmpty()) {
                errors.add(error(row, "options", "Leave the answers and correct columns empty for essay"));
            }
        } else if (kind != null) {
            Set<Integer> correct = correctIndexes(row, answers.size(), errors);
            for (int i = 0; i < answers.size(); i++) {
                options.add(new OptionRequest(answers.get(i), correct.contains(i)));
            }
        }

        if (errors.size() > errorsBefore) {
            return null;
        }
        return new QuestionRequest(kind, row.cell(PROMPT), time, YES.contains(ignore), options, accepted, null);
    }

    /** "A", "a, c" or "B;D" -> answer indexes. */
    private static Set<Integer> correctIndexes(SheetRow row, int answerCount, List<RowError> errors) {
        String text = row.cell(CORRECT).toUpperCase(Locale.ROOT);
        if (text.isEmpty()) {
            errors.add(error(row, "correct", "Write the letter of the correct answer, e.g. A or A,C"));
            return Set.of();
        }
        Set<Integer> indexes = new TreeSet<>();
        for (String letter : text.split("[,;\\s]+")) {
            int index = letter.length() == 1 ? letter.charAt(0) - 'A' : -1;
            if (index < 0 || index >= ANSWER_COLUMNS) {
                errors.add(error(row, "correct", "Use the letters A-F, e.g. A or A,C"));
                return Set.of();
            }
            if (index >= answerCount) {
                errors.add(error(row, "correct", "Answer " + letter + " is empty"));
                return Set.of();
            }
            indexes.add(index);
        }
        return indexes;
    }

    private static String title(String title, String fileName) {
        String value;
        if (title != null && !title.isBlank()) {
            value = title;
        } else if (fileName != null && !fileName.isBlank()) {
            int dot = fileName.lastIndexOf('.');
            value = dot > 0 ? fileName.substring(0, dot) : fileName;
        } else {
            value = "Imported quiz";
        }
        value = value.strip();
        return value.length() > MAX_TITLE_LENGTH ? value.substring(0, MAX_TITLE_LENGTH).strip() : value;
    }

    /** "options[1].label" -> "options", "acceptedAnswers[0].<list element>" -> "acceptedAnswers". */
    private static String field(String path) {
        return path.split("[\\[.]", 2)[0];
    }

    private static RowError error(SheetRow row, String field, String message) {
        return new RowError(row.number(), field, message);
    }
}
