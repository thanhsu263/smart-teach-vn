package com.smartteach.classroom.service;

import static com.smartteach.common.spreadsheet.TestWorkbooks.xlsx;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.smartteach.classroom.dto.AddStudentsRequest;
import com.smartteach.classroom.dto.StudentCodeResponse;
import com.smartteach.classroom.dto.StudentImportResponse;
import com.smartteach.classroom.dto.StudentResponse;
import com.smartteach.common.exception.ApiException;
import com.smartteach.common.spreadsheet.ImportFailedException;
import com.smartteach.common.spreadsheet.RowError;
import com.smartteach.common.spreadsheet.SheetRow;
import com.smartteach.common.spreadsheet.TestWorkbooks;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StudentImportServiceTest {

    @Mock
    StudentService studentService;

    @InjectMocks
    StudentImportService service;

    @Test
    void findsTheHeaderBelowTitleRowsAndSkipsUnfilledNumberedRows() {
        List<SheetRow> rows = List.of(
                row(1, "DANH SÁCH LỚP 10A1"),
                row(3, "STT", "  HỌ   VÀ TÊN "),
                row(4, "1", "Nguyễn Văn An"),
                row(5, "2", ""),
                row(6, "3", "Trần Thị Bình"));

        assertThat(StudentImportService.names(rows, 0)).containsExactly("Nguyễn Văn An", "Trần Thị Bình");
    }

    @Test
    void reportsEveryWrongRow() {
        List<SheetRow> rows = new ArrayList<>();
        rows.add(row(1, "Họ tên"));
        rows.add(row(2, "x".repeat(StudentImportService.MAX_NAME_LENGTH + 1)));
        for (int i = 0; i < 4; i++) {
            rows.add(row(3 + i, "Học sinh " + i));
        }

        // 97 students already: room for 3 of the 5 names.
        assertThatThrownBy(() -> StudentImportService.names(rows, 97))
                .isInstanceOfSatisfying(ImportFailedException.class, e -> assertThat(e.getErrors())
                        .extracting(RowError::row, RowError::field)
                        .containsExactly(tuple(2, "name"), tuple(5, "name")));
    }

    @Test
    void fileWithoutNameColumnOrNamesIsRefused() {
        assertThatThrownBy(() -> StudentImportService.names(List.of(row(1, "Lớp", "Điểm")), 0))
                .isInstanceOf(ApiException.class).hasMessageContaining("\"Họ và tên\" column");
        assertThatThrownBy(() -> StudentImportService.names(List.of(row(1, "Name"), row(2, "")), 0))
                .isInstanceOf(ApiException.class).hasMessageContaining("No student names");
    }

    @Test
    void dryRunOnlyReturnsTheNames() {
        when(studentService.list(1L, 2L)).thenReturn(List.of());

        StudentImportResponse response = service.importFile(1L, 2L,
                xlsx(new String[] {"Họ và tên"}, new String[] {"An"}, new String[] {"Bình"}), true);

        assertThat(response.dryRun()).isTrue();
        assertThat(response.names()).containsExactly("An", "Bình");
        assertThat(response.students()).isEmpty();
        verify(studentService, never()).addAll(any(), any(), any());
    }

    @Test
    void importSavesTheNamesOfTheTemplate() {
        when(studentService.list(1L, 2L)).thenReturn(Collections.nCopies(2, (StudentResponse) null));
        when(studentService.addAll(eq(1L), eq(2L), any())).thenAnswer(call -> {
            AddStudentsRequest request = call.getArgument(2);
            return request.names().stream().map(n -> new StudentCodeResponse(1L, n, 0, "CODE", "CODE")).toList();
        });

        StudentImportResponse response = service.importFile(1L, 2L,
                TestWorkbooks.template("student-list-template.xlsx"), false);

        assertThat(response.dryRun()).isFalse();
        assertThat(response.names()).containsExactly("Nguyễn Văn An", "Trần Thị Bình", "Lê Hoàng Cường");
        assertThat(response.students()).hasSize(3);
    }

    private static SheetRow row(int number, String... cells) {
        return new SheetRow(number, List.of(cells));
    }
}
