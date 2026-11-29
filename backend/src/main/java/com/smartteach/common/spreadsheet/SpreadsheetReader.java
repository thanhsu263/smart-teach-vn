package com.smartteach.common.spreadsheet;

import com.smartteach.common.exception.ApiException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipInputStream;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;

/**
 * Reads the first sheet of an uploaded .xlsx (or .csv) file into rows of text. The type comes
 * from the first bytes of the content, not from the file name, which the client chooses freely.
 *
 * <p>An .xlsx file is a zip archive, so a small upload can unpack to gigabytes (a "zip bomb").
 * Before POI opens it, the archive is unpacked once into nothing while counting the bytes; it is
 * refused as soon as the total passes {@link #MAX_UNZIPPED_BYTES}. Rows are limited as well.
 */
public final class SpreadsheetReader {

    public static final long MAX_FILE_BYTES = 2L * 1024 * 1024;
    /** A real 2 MB list unpacks to roughly 10 MB; anything far beyond that is not a class list. */
    static final long MAX_UNZIPPED_BYTES = 20L * 1024 * 1024;
    /** A normal workbook has about 10 parts (sheets, styles, shared strings, ...). */
    static final int MAX_ZIP_ENTRIES = 100;
    /** Cells to the right of this are ignored; the templates use 11 columns. */
    static final int MAX_COLUMNS = 30;

    private static final byte[] ZIP = {0x50, 0x4B, 0x03, 0x04};
    private static final byte[] OLE2 = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0};
    private static final char BOM = 0xFEFF;

    private SpreadsheetReader() {
    }

    /**
     * Returns the rows that have at least one filled cell, in file order.
     *
     * @param csvAllowed whether plain UTF-8 text is accepted as CSV
     * @param maxRows    the most filled rows the file may have (header included)
     */
    public static List<SheetRow> read(byte[] content, boolean csvAllowed, int maxRows) {
        if (content.length == 0) {
            throw ApiException.badRequest("The file is empty");
        }
        if (content.length > MAX_FILE_BYTES) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "The file is larger than 2 MB");
        }
        if (startsWith(content, ZIP)) {
            checkUnzippedSize(content);
            return readXlsx(content, maxRows);
        }
        if (startsWith(content, OLE2)) {
            throw ApiException.badRequest("Old .xls files are not supported; save the file as .xlsx");
        }
        if (csvAllowed) {
            return readCsv(content, maxRows);
        }
        throw notXlsx();
    }

    /** Lower case, NFC, single spaces: for comparing header texts such as "Họ và tên". */
    public static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFC).strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static void checkUnzippedSize(byte[] content) {
        long total = 0;
        int entries = 0;
        byte[] buffer = new byte[8192];
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content))) {
            while (zip.getNextEntry() != null) {
                if (++entries > MAX_ZIP_ENTRIES) {
                    throw tooBigUnzipped();
                }
                for (int n = zip.read(buffer); n > 0; n = zip.read(buffer)) {
                    total += n;
                    if (total > MAX_UNZIPPED_BYTES) {
                        throw tooBigUnzipped();
                    }
                }
            }
        } catch (IOException e) {
            throw notXlsx();
        }
        if (entries == 0) {
            throw notXlsx();
        }
    }

    private static List<SheetRow> readXlsx(byte[] content, int maxRows) {
        try (Workbook workbook = openXlsx(content)) {
            if (workbook.getNumberOfSheets() == 0) {
                throw notXlsx();
            }
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();
            // A formula cell is read as the value Excel saved with it; nothing is calculated here.
            formatter.setUseCachedValuesForFormulaCells(true);
            List<SheetRow> rows = new ArrayList<>();
            for (Row row : sheet) {
                List<String> cells = new ArrayList<>();
                int last = Math.min(row.getLastCellNum(), MAX_COLUMNS);
                for (int i = 0; i < last; i++) {
                    cells.add(formatter.formatCellValue(row.getCell(i)));
                }
                addIfFilled(rows, row.getRowNum() + 1, cells, maxRows);
            }
            return rows;
        } catch (IOException e) {
            throw notXlsx();
        }
    }

    /** Any zip that is not a workbook (a .docx, a renamed archive) fails here. */
    private static Workbook openXlsx(byte[] content) {
        try (InputStream in = new ByteArrayInputStream(content)) {
            return new XSSFWorkbook(in);
        } catch (IOException | RuntimeException e) {
            throw notXlsx();
        }
    }

    private static List<SheetRow> readCsv(byte[] content, int maxRows) {
        // Checked before decoding, so an image or a renamed program gets "not a spreadsheet",
        // and only real text in another encoding gets the "CSV UTF-8" hint.
        if (isBinary(content)) {
            throw notXlsx();
        }
        String text = decodeUtf8(content);
        if (!text.isEmpty() && text.charAt(0) == BOM) {
            text = text.substring(1);  // the BOM Excel writes for "CSV UTF-8"
        }
        char delimiter = delimiter(text);
        List<SheetRow> rows = new ArrayList<>();
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        int line = 1;
        int rowStart = 1;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c != '"') {
                    line += c == '\n' ? 1 : 0;
                    cell.append(c);
                } else if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else {
                    quoted = false;
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == delimiter) {
                cells.add(cell.toString());
                cell.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                cells.add(cell.toString());
                addIfFilled(rows, rowStart, cells, maxRows);
                cells = new ArrayList<>();
                cell.setLength(0);
                rowStart = ++line;
            } else {
                cell.append(c);
            }
        }
        cells.add(cell.toString());
        addIfFilled(rows, rowStart, cells, maxRows);
        return rows;
    }

    /** Text files have no control bytes other than tab, line feed and carriage return. */
    private static boolean isBinary(byte[] content) {
        for (byte b : content) {
            if (b >= 0 && b < 0x20 && b != '\t' && b != '\n' && b != '\r') {
                return true;
            }
        }
        return false;
    }

    private static String decodeUtf8(byte[] content) {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(content))
                    .toString();
        } catch (CharacterCodingException e) {
            throw ApiException.badRequest("CSV files must be saved as \"CSV UTF-8\"; or upload an .xlsx file");
        }
    }

    /** Excel in Vietnamese settings writes ";" instead of ","; take whichever the first line uses most. */
    private static char delimiter(String text) {
        int end = text.indexOf('\n');
        String firstLine = end < 0 ? text : text.substring(0, end);
        long commas = firstLine.chars().filter(c -> c == ',').count();
        long semicolons = firstLine.chars().filter(c -> c == ';').count();
        long tabs = firstLine.chars().filter(c -> c == '\t').count();
        if (semicolons > commas && semicolons >= tabs) {
            return ';';
        }
        return tabs > commas ? '\t' : ',';
    }

    private static void addIfFilled(List<SheetRow> rows, int number, List<String> cells, int maxRows) {
        List<String> trimmed = cells.stream().limit(MAX_COLUMNS).map(String::strip).toList();
        if (trimmed.stream().allMatch(String::isEmpty)) {
            return;
        }
        if (rows.size() == maxRows) {
            throw ApiException.badRequest("The file has more than " + maxRows + " filled rows");
        }
        rows.add(new SheetRow(number, trimmed));
    }

    private static boolean startsWith(byte[] content, byte[] magic) {
        if (content.length < magic.length) {
            return false;
        }
        for (int i = 0; i < magic.length; i++) {
            if (content[i] != magic[i]) {
                return false;
            }
        }
        return true;
    }

    private static ApiException notXlsx() {
        return ApiException.badRequest("Not an Excel .xlsx file");
    }

    private static ApiException tooBigUnzipped() {
        return ApiException.badRequest("The file unpacks to more than 20 MB; it is not a normal spreadsheet");
    }
}
