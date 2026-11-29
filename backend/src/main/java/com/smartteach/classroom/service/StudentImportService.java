package com.smartteach.classroom.service;

import com.smartteach.classroom.dto.AddStudentsRequest;
import com.smartteach.classroom.dto.StudentImportResponse;
import com.smartteach.common.exception.ApiException;
import com.smartteach.common.spreadsheet.ImportFailedException;
import com.smartteach.common.spreadsheet.RowError;
import com.smartteach.common.spreadsheet.SheetRow;
import com.smartteach.common.spreadsheet.SpreadsheetReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Adds a class list from .xlsx or .csv. The names are in the column headed "Họ và tên" (or a
 * similar header); school lists often have a title and other columns (STT, birthday), which are
 * skipped. Either every name is valid and all are added, or nothing is saved.
 */
@Service
@RequiredArgsConstructor
public class StudentImportService {

    static final int MAX_NAME_LENGTH = 100;
    /** The header may come after a few title rows ("DANH SÁCH LỚP 10A1", school name, ...). */
    private static final int HEADER_SEARCH_ROWS = 10;
    private static final int MAX_ROWS = HEADER_SEARCH_ROWS + StudentService.MAX_STUDENTS_PER_CLASS;
    private static final Set<String> NAME_HEADERS = Set.of(
            "họ và tên", "họ tên", "tên", "họ và tên học sinh", "tên học sinh", "name", "full name");

    private final StudentService studentService;

    public StudentImportResponse importFile(Long ownerId, Long classId, byte[] content, boolean dryRun) {
        int existing = studentService.list(ownerId, classId).size();  // 404 for another teacher's class
        List<String> names = names(SpreadsheetReader.read(content, true, MAX_ROWS), existing);
        if (dryRun) {
            return new StudentImportResponse(true, names, List.of());
        }
        // addAll checks the limit again with the class locked, in case of a parallel import.
        return new StudentImportResponse(false, names,
                studentService.addAll(ownerId, classId, new AddStudentsRequest(names)));
    }

    static List<String> names(List<SheetRow> rows, int existing) {
        int headerIndex = -1;
        int column = -1;
        for (int i = 0; i < Math.min(rows.size(), HEADER_SEARCH_ROWS) && column < 0; i++) {
            List<String> cells = rows.get(i).cells();
            for (int c = 0; c < cells.size() && column < 0; c++) {
                if (NAME_HEADERS.contains(SpreadsheetReader.normalize(cells.get(c)))) {
                    headerIndex = i;
                    column = c;
                }
            }
        }
        if (column < 0) {
            throw ApiException.badRequest("No \"Họ và tên\" column found in the first " + HEADER_SEARCH_ROWS + " rows");
        }

        List<String> names = new ArrayList<>();
        List<RowError> errors = new ArrayList<>();
        int room = StudentService.MAX_STUDENTS_PER_CLASS - existing;
        for (SheetRow row : rows.subList(headerIndex + 1, rows.size())) {
            String name = row.cell(column);
            if (name.isEmpty()) {
                continue;  // e.g. a numbered row in the template that was not filled in
            }
            if (name.length() > MAX_NAME_LENGTH) {
                errors.add(new RowError(row.number(), "name", "At most " + MAX_NAME_LENGTH + " characters"));
            }
            if (names.size() == room) {
                errors.add(new RowError(row.number(), "name", "A class can have at most "
                        + StudentService.MAX_STUDENTS_PER_CLASS + " students (it has " + existing + ")"));
            }
            names.add(name);
        }
        if (names.isEmpty()) {
            throw ApiException.badRequest("No student names under the \"Họ và tên\" header");
        }
        if (!errors.isEmpty()) {
            throw new ImportFailedException(errors);
        }
        return names;
    }
}
