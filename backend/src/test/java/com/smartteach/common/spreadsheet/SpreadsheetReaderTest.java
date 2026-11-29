package com.smartteach.common.spreadsheet;

import static com.smartteach.common.spreadsheet.TestWorkbooks.xlsx;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartteach.common.exception.ApiException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class SpreadsheetReaderTest {

    private static final char BOM = 0xFEFF;

    @Test
    void readsTheFirstSheetAndSkipsEmptyRows() {
        byte[] file = xlsx(
                new String[] {"STT", "Họ và tên"},
                new String[] {},
                new String[] {"1", "  Nguyễn Văn An  "},
                new String[] {null, null},
                new String[] {"2", "Trần Thị Bình"});

        List<SheetRow> rows = SpreadsheetReader.read(file, false, 10);

        assertThat(rows).extracting(SheetRow::number).containsExactly(1, 3, 5);
        assertThat(rows.get(1).cells()).containsExactly("1", "Nguyễn Văn An");
        assertThat(rows.get(2).cell(1)).isEqualTo("Trần Thị Bình");
        assertThat(rows.get(2).cell(7)).isEmpty();
    }

    @Test
    void readsCsvWithBomSemicolonsQuotesAndCrLf() {
        String csv = BOM + "STT;Họ và tên\r\n1;\"Lê; \"\"Cường\"\"\"\r\n\r\n2;Phạm Dung\r\n";

        List<SheetRow> rows = SpreadsheetReader.read(csv.getBytes(StandardCharsets.UTF_8), true, 10);

        assertThat(rows).extracting(SheetRow::number).containsExactly(1, 2, 4);
        assertThat(rows.get(0).cells()).containsExactly("STT", "Họ và tên");
        assertThat(rows.get(1).cell(1)).isEqualTo("Lê; \"Cường\"");
        assertThat(rows.get(2).cell(1)).isEqualTo("Phạm Dung");
    }

    @Test
    void readsCommaAndTabSeparatedCsv() {
        assertThat(SpreadsheetReader.read("a,b\n1,2".getBytes(StandardCharsets.UTF_8), true, 10).get(1).cells())
                .containsExactly("1", "2");
        assertThat(SpreadsheetReader.read("a\tb\n1\t2".getBytes(StandardCharsets.UTF_8), true, 10).get(1).cells())
                .containsExactly("1", "2");
    }

    @Test
    void theTemplatesInDocsCanBeRead() {
        assertThat(SpreadsheetReader.read(TestWorkbooks.template("student-list-template.xlsx"), true, 200))
                .isNotEmpty();
        assertThat(SpreadsheetReader.read(TestWorkbooks.template("student-list-example.csv"), true, 200))
                .hasSize(4);
    }

    @Test
    void emptyAndTooLargeFilesAreRefused() {
        assertStatus(() -> SpreadsheetReader.read(new byte[0], true, 10), HttpStatus.BAD_REQUEST, "empty");

        byte[] big = new byte[(int) SpreadsheetReader.MAX_FILE_BYTES + 1];
        assertStatus(() -> SpreadsheetReader.read(big, true, 10), HttpStatus.CONTENT_TOO_LARGE, "2 MB");
    }

    @Test
    void theTypeComesFromTheContentNotTheName() {
        // An old .xls file (OLE2 header).
        byte[] xls = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1};
        assertStatus(() -> SpreadsheetReader.read(xls, true, 10), HttpStatus.BAD_REQUEST, ".xls");

        // A PNG renamed to .xlsx.
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D};
        assertStatus(() -> SpreadsheetReader.read(png, false, 10), HttpStatus.BAD_REQUEST, "Not an Excel");
        // Where CSV is allowed it is still binary, not text in another encoding.
        assertStatus(() -> SpreadsheetReader.read(png, true, 10), HttpStatus.BAD_REQUEST, "Not an Excel");
        // A CSV saved in a legacy code page (é in Windows-1252) gets the encoding hint.
        byte[] legacy = {'T', (byte) 0xE9, 'n', '\r', '\n', 'A', 'n'};
        assertStatus(() -> SpreadsheetReader.read(legacy, true, 10), HttpStatus.BAD_REQUEST, "CSV UTF-8");

        // A Word document (also a zip) or any other archive.
        byte[] docx = zip(1, 100, "word/document.xml");
        assertStatus(() -> SpreadsheetReader.read(docx, false, 10), HttpStatus.BAD_REQUEST, "Not an Excel");
        // Text with NUL bytes is binary, not CSV.
        byte[] binary = "a,b\0c".getBytes(StandardCharsets.UTF_8);
        assertStatus(() -> SpreadsheetReader.read(binary, true, 10), HttpStatus.BAD_REQUEST, "Not an Excel");
    }

    @Test
    void csvMustBeUtf8() {
        byte[] windows1258 = "Họ và tên".getBytes(Charset.forName("windows-1258"));

        assertStatus(() -> SpreadsheetReader.read(windows1258, true, 10), HttpStatus.BAD_REQUEST, "CSV UTF-8");
    }

    @Test
    void zipBombIsRefusedBeforePoiOpensIt() {
        // 21 MB of zeros packs into a few kilobytes.
        byte[] bomb = zip(1, (int) SpreadsheetReader.MAX_UNZIPPED_BYTES + 1024 * 1024, "xl/worksheets/sheet1.xml");
        assertThat(bomb.length).isLessThan(100 * 1024);

        assertStatus(() -> SpreadsheetReader.read(bomb, false, 10), HttpStatus.BAD_REQUEST, "unpacks to more than");
    }

    @Test
    void zipWithTooManyEntriesIsRefused() {
        byte[] file = zip(SpreadsheetReader.MAX_ZIP_ENTRIES + 1, 10, "part");

        assertStatus(() -> SpreadsheetReader.read(file, false, 10), HttpStatus.BAD_REQUEST, "unpacks to more than");
    }

    @Test
    void tooManyFilledRowsAreRefused() {
        String[][] rows = new String[6][];
        for (int i = 0; i < rows.length; i++) {
            rows[i] = new String[] {"Học sinh " + i};
        }
        byte[] file = xlsx(rows);

        assertThat(SpreadsheetReader.read(file, false, 6)).hasSize(6);
        assertStatus(() -> SpreadsheetReader.read(file, false, 5), HttpStatus.BAD_REQUEST, "more than 5 filled rows");
        assertStatus(() -> SpreadsheetReader.read("a\nb\nc".getBytes(StandardCharsets.UTF_8), true, 2),
                HttpStatus.BAD_REQUEST, "more than 2 filled rows");
    }

    @Test
    void cellsRightOfTheColumnLimitAreIgnored() {
        String[] wide = new String[SpreadsheetReader.MAX_COLUMNS + 5];
        Arrays.fill(wide, "x");

        assertThat(SpreadsheetReader.read(xlsx(wide), false, 10).getFirst().cells())
                .hasSize(SpreadsheetReader.MAX_COLUMNS);
    }

    @Test
    void normalizeIgnoresCaseSpacesAndUnicodeForm() {
        String decomposed = Normalizer.normalize("Họ  và Tên ", Normalizer.Form.NFD);

        assertThat(SpreadsheetReader.normalize(decomposed)).isEqualTo("họ và tên");
    }

    private static void assertStatus(ThrowingCallable call, HttpStatus status, String message) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatus()).isEqualTo(status))
                .hasMessageContaining(message);
    }

    /** {@code entries} entries of {@code size} zero bytes each. */
    private static byte[] zip(int entries, int size, String name) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            byte[] zeros = new byte[64 * 1024];
            for (int i = 0; i < entries; i++) {
                zip.putNextEntry(new ZipEntry(entries == 1 ? name : name + i));
                for (int left = size; left > 0; left -= zeros.length) {
                    zip.write(zeros, 0, Math.min(left, zeros.length));
                }
                zip.closeEntry();
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return bytes.toByteArray();
    }
}
