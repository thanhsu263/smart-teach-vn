package com.smartteach.assignment.service;

import com.smartteach.assignment.dto.AnalyticsResponse;
import com.smartteach.assignment.dto.AnalyticsResponse.QuestionStats;
import com.smartteach.assignment.dto.AnalyticsResponse.StudentProgress;
import com.smartteach.assignment.entity.Assignment;
import com.smartteach.assignment.entity.AttemptStatus;
import com.smartteach.assignment.repository.AnswerMark;
import com.smartteach.assignment.repository.AttemptAnswerRepository;
import com.smartteach.quiz.dto.QuestionResponse;
import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Results of one assignment as an .xlsx file: sheet "Kết quả" has one row per student (status,
 * score, submit time, right or wrong per question), sheet "Thống kê" the same numbers as the
 * analytics page. Loading and writing are separate so a 404 can still be sent before the file starts.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ResultsExportService {

    static final String RIGHT = "✓";
    static final String WRONG = "✗";
    static final String UNANSWERED = "–";
    /** Rows kept in memory while writing; older rows go to a temporary file (SXSSF). */
    private static final int ROWS_IN_MEMORY = 100;
    private static final int FIRST_QUESTION_COLUMN = 7;
    private static final Map<String, String> STATUS_LABELS = Map.of(
            AnalyticsService.NOT_STARTED, "Chưa làm",
            AttemptStatus.IN_PROGRESS.getValue(), "Đang làm",
            AttemptStatus.PENDING_REVIEW.getValue(), "Chờ chấm",
            AttemptStatus.SUBMITTED.getValue(), "Đã nộp");

    private final AssignmentService assignmentService;
    private final AnalyticsService analyticsService;
    private final AttemptAnswerRepository answerRepository;
    private final QuizSnapshots snapshots;

    /** {@code marks}: student id -> question position -> correct. Only submitted attempts have marks. */
    public record Results(String title, List<QuestionResponse> questions, AnalyticsResponse analytics,
                          Map<Long, Map<Integer, Boolean>> marks) {
    }

    public Results load(Long ownerId, Long assignmentId) {
        Assignment assignment = assignmentService.findOwned(ownerId, assignmentId);
        List<QuestionResponse> questions = assignment.getQuizSnapshot() == null
                ? List.of()  // draft: no questions yet
                : snapshots.read(assignment.getQuizSnapshot()).questions();
        Map<Long, Map<Integer, Boolean>> marks = new HashMap<>();
        for (AnswerMark mark : answerRepository.findMarks(assignmentId, AttemptStatus.SUBMITTED)) {
            marks.computeIfAbsent(mark.studentId(), id -> new HashMap<>()).put(mark.position(), mark.correct());
        }
        return new Results(assignment.getTitle(), questions, analyticsService.analytics(assignment), marks);
    }

    // Names are written as text cells, so a name such as "=1+1" is never run as a formula.
    public void write(Results results, OutputStream out) throws IOException {
        try (SXSSFWorkbook workbook = new SXSSFWorkbook(ROWS_IN_MEMORY)) {
            try {
                CellStyle bold = workbook.createCellStyle();
                Font font = workbook.createFont();
                font.setBold(true);
                bold.setFont(font);
                CellStyle dateTime = workbook.createCellStyle();
                dateTime.setDataFormat(workbook.createDataFormat().getFormat("dd/mm/yyyy hh:mm"));

                writeResults(workbook.createSheet("Kết quả"), results, bold, dateTime);
                writeStats(workbook.createSheet("Thống kê"), results, bold);
                workbook.write(out);
            } finally {
                workbook.dispose();  // deletes the temporary files
            }
        }
    }

    private static void writeResults(Sheet sheet, Results results, CellStyle bold, CellStyle dateTime) {
        List<QuestionResponse> questions = results.questions();
        Row header = sheet.createRow(0);
        String[] titles = {"STT", "Học sinh", "Trạng thái", "Điểm (/100)", "Số câu đúng", "Nộp lúc", "Rời tab"};
        for (int i = 0; i < titles.length; i++) {
            text(header, i, titles[i], bold);
        }
        for (int i = 0; i < questions.size(); i++) {
            text(header, FIRST_QUESTION_COLUMN + i, "Câu " + (i + 1), bold);
        }

        int rowIndex = 1;
        for (StudentProgress student : results.analytics().students()) {
            Row row = sheet.createRow(rowIndex);
            row.createCell(0).setCellValue(rowIndex);
            text(row, 1, student.name(), null);
            text(row, 2, STATUS_LABELS.getOrDefault(student.status(), student.status()), null);
            if (student.tabLeaves() != null) {
                row.createCell(6).setCellValue(student.tabLeaves());
            }
            if (student.submittedAt() != null) {
                row.createCell(5).setCellValue(LocalDateTime.ofInstant(student.submittedAt(), AssignmentEmails.ZONE));
                row.getCell(5).setCellStyle(dateTime);
            }
            // A handed-in attempt whose essays are not graded yet has no score and no marks.
            if (student.score() != null) {
                row.createCell(3).setCellValue(student.score());
                row.createCell(4).setCellValue(student.correctCount());
                Map<Integer, Boolean> marks = results.marks().getOrDefault(student.studentId(), Map.of());
                for (int i = 0; i < questions.size(); i++) {
                    Boolean correct = marks.get(questions.get(i).position());
                    String mark = correct == null ? UNANSWERED : correct ? RIGHT : WRONG;
                    text(row, FIRST_QUESTION_COLUMN + i, mark, null);
                }
            }
            rowIndex++;
        }

        sheet.createFreezePane(2, 1);  // the header row and the names stay visible while scrolling
        int[] widths = {6, 28, 12, 12, 12, 18, 9};
        for (int i = 0; i < widths.length; i++) {
            sheet.setColumnWidth(i, widths[i] * 256);
        }
    }

    private static void writeStats(Sheet sheet, Results results, CellStyle bold) {
        AnalyticsResponse analytics = results.analytics();
        List<Integer> scores = analytics.students().stream()
                .filter(s -> s.submittedAt() != null)
                .map(StudentProgress::score)
                .filter(Objects::nonNull)
                .toList();
        int rowIndex = 0;
        rowIndex = pair(sheet, rowIndex, "Bài tập", results.title(), bold);
        rowIndex = pair(sheet, rowIndex, "Số học sinh", analytics.studentCount(), bold);
        rowIndex = pair(sheet, rowIndex, "Đã nộp", analytics.submittedCount(), bold);
        rowIndex = pair(sheet, rowIndex, "Đang làm", analytics.inProgressCount(), bold);
        rowIndex = pair(sheet, rowIndex, "Chưa làm",
                analytics.studentCount() - analytics.submittedCount() - analytics.inProgressCount(), bold);
        rowIndex = pair(sheet, rowIndex, "Điểm trung bình", analytics.averageScore(), bold);
        rowIndex = pair(sheet, rowIndex, "Điểm cao nhất",
                scores.stream().mapToInt(Integer::intValue).max().stream().boxed().findFirst().orElse(null), bold);
        rowIndex = pair(sheet, rowIndex, "Điểm thấp nhất",
                scores.stream().mapToInt(Integer::intValue).min().stream().boxed().findFirst().orElse(null), bold);

        Row header = sheet.createRow(++rowIndex);
        String[] titles = {"Câu", "Nội dung", "Số bài trả lời", "Số bài đúng", "Tỉ lệ đúng (%)"};
        for (int i = 0; i < titles.length; i++) {
            text(header, i, titles[i], bold);
        }
        for (QuestionStats question : analytics.questions()) {
            Row row = sheet.createRow(++rowIndex);
            row.createCell(0).setCellValue(question.position() + 1);
            text(row, 1, question.prompt(), null);
            row.createCell(2).setCellValue(question.answered());
            row.createCell(3).setCellValue(question.correct());
            if (question.correctRate() != null) {
                row.createCell(4).setCellValue(question.correctRate());
            }
        }
        int[] widths = {18, 60, 16, 14, 16};
        for (int i = 0; i < widths.length; i++) {
            sheet.setColumnWidth(i, widths[i] * 256);
        }
    }

    /** A label and its value; an empty value cell when the value is null (e.g. nobody submitted). */
    private static int pair(Sheet sheet, int rowIndex, String label, Object value, CellStyle bold) {
        Row row = sheet.createRow(rowIndex);
        text(row, 0, label, bold);
        if (value instanceof Number number) {
            row.createCell(1).setCellValue(number.doubleValue());
        } else if (value != null) {
            text(row, 1, value.toString(), null);
        }
        return rowIndex + 1;
    }

    private static void text(Row row, int column, String value, CellStyle style) {
        var cell = row.createCell(column);
        cell.setCellValue(value);
        if (style != null) {
            cell.setCellStyle(style);
        }
    }
}
