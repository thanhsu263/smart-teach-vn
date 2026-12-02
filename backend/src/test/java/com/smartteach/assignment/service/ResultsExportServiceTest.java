package com.smartteach.assignment.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartteach.assignment.dto.AnalyticsResponse;
import com.smartteach.assignment.dto.AnalyticsResponse.QuestionStats;
import com.smartteach.assignment.dto.AnalyticsResponse.StudentProgress;
import com.smartteach.assignment.service.ResultsExportService.Results;
import com.smartteach.quiz.dto.QuestionResponse;
import com.smartteach.quiz.entity.QuestionKind;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class ResultsExportServiceTest {

    private final ResultsExportService service = new ResultsExportService(null, null, null, null);

    @Test
    void writesOneRowPerStudentAndAStatisticsSheet() throws IOException {
        Instant submitted = Instant.parse("2026-11-20T02:30:00Z");  // 09:30 in Vietnam
        AnalyticsResponse analytics = new AnalyticsResponse(4, 2, 1, 1, 50.0,
                List.of(new QuestionStats(0, "1 + 1 = ?", 1, 1, 100.0),
                        new QuestionStats(1, "Thủ đô?", 0, 0, 0.0)),
                List.of(new StudentProgress(10L, 1L, "=HYPERLINK(\"x\")", "submitted", 50, 1, submitted, 3),
                        new StudentProgress(11L, 2L, "Bình", "in_progress", null, null, null, 0),
                        new StudentProgress(12L, null, "Chi", "not_started", null, null, null, null),
                        new StudentProgress(13L, 3L, "Dũng", "pending_review", null, null, submitted, 0)));
        Results results = new Results("Kiểm tra 15 phút",
                List.of(question(0, "1 + 1 = ?"), question(1, "Thủ đô?")), analytics,
                Map.of(10L, Map.of(0, true)));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        service.write(results, out);

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(out.toByteArray()))) {
            Sheet sheet = workbook.getSheet("Kết quả");
            assertThat(texts(sheet.getRow(0))).containsExactly(
                    "STT", "Học sinh", "Trạng thái", "Điểm (/100)", "Số câu đúng", "Nộp lúc", "Rời tab", "Câu 1", "Câu 2");
            Row an = sheet.getRow(1);
            // A name that looks like a formula stays text.
            assertThat(an.getCell(1).getCellType()).isEqualTo(CellType.STRING);
            assertThat(an.getCell(1).getStringCellValue()).isEqualTo("=HYPERLINK(\"x\")");
            assertThat(an.getCell(2).getStringCellValue()).isEqualTo("Đã nộp");
            assertThat(an.getCell(3).getNumericCellValue()).isEqualTo(50);
            assertThat(an.getCell(5).getLocalDateTimeCellValue()).isEqualTo(LocalDateTime.of(2026, 11, 20, 9, 30));
            assertThat(an.getCell(6).getNumericCellValue()).isEqualTo(3);
            assertThat(an.getCell(7).getStringCellValue()).isEqualTo(ResultsExportService.RIGHT);
            assertThat(an.getCell(8).getStringCellValue()).isEqualTo(ResultsExportService.UNANSWERED);
            assertThat(texts(sheet.getRow(2))).containsExactly("", "Bình", "Đang làm", "", "", "", "");
            assertThat(sheet.getRow(2).getCell(6).getNumericCellValue()).isZero();
            assertThat(sheet.getRow(3).getCell(2).getStringCellValue()).isEqualTo("Chưa làm");
            assertThat(sheet.getRow(3).getCell(3)).isNull();
            assertThat(sheet.getRow(4).getCell(2).getStringCellValue()).isEqualTo("Chờ chấm");

            Sheet stats = workbook.getSheet("Thống kê");
            assertThat(stats.getRow(0).getCell(1).getStringCellValue()).isEqualTo("Kiểm tra 15 phút");
            assertThat(stats.getRow(1).getCell(1).getNumericCellValue()).isEqualTo(4);
            assertThat(stats.getRow(4).getCell(1).getNumericCellValue()).isEqualTo(1);  // not started
            assertThat(stats.getRow(5).getCell(1).getNumericCellValue()).isEqualTo(50.0);
            assertThat(stats.getRow(6).getCell(1).getNumericCellValue()).isEqualTo(50);  // highest
            assertThat(stats.getRow(9).getCell(0).getStringCellValue()).isEqualTo("Câu");
            assertThat(stats.getRow(10).getCell(1).getStringCellValue()).isEqualTo("1 + 1 = ?");
            assertThat(stats.getRow(11).getCell(4).getNumericCellValue()).isEqualTo(0.0);
        }
    }

    @Test
    void nobodySubmittedLeavesTheAverageEmpty() throws IOException {
        AnalyticsResponse analytics = new AnalyticsResponse(1, 0, 0, 0, null, List.of(),
                List.of(new StudentProgress(1L, null, "An", "not_started", null, null, null, null)));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        service.write(new Results("Nháp", List.of(), analytics, Map.of()), out);

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(out.toByteArray()))) {
            assertThat(workbook.getSheet("Thống kê").getRow(5).getCell(1)).isNull();
            assertThat(workbook.getSheet("Kết quả").getRow(0).getLastCellNum()).isEqualTo((short) 7);
        }
    }

    private static QuestionResponse question(int position, String prompt) {
        return new QuestionResponse(position, QuestionKind.SINGLE, prompt, 20, false, List.of(), List.of(), List.of());
    }

    /** The texts of the row; a number cell becomes "". */
    private static List<String> texts(Row row) {
        List<String> texts = new ArrayList<>();
        for (int i = 0; i < row.getLastCellNum(); i++) {
            var cell = row.getCell(i);
            texts.add(cell != null && cell.getCellType() == CellType.STRING ? cell.getStringCellValue() : "");
        }
        return texts;
    }
}
