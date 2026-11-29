package com.smartteach.common.spreadsheet;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/** Builds small .xlsx files in memory for the import tests. */
public final class TestWorkbooks {

    private TestWorkbooks() {
    }

    /** One sheet; each array is a row, null leaves the cell out. Values that look like numbers become numbers. */
    public static byte[] xlsx(String[]... rows) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Sheet1");
            for (int r = 0; r < rows.length; r++) {
                Row row = sheet.createRow(r);
                for (int c = 0; c < rows[r].length; c++) {
                    String value = rows[r][c];
                    if (value == null) {
                        continue;
                    }
                    if (value.matches("\\d+")) {
                        row.createCell(c).setCellValue(Integer.parseInt(value));
                    } else {
                        row.createCell(c).setCellValue(value);
                    }
                }
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A file from docs/templates; tests run in backend/. */
    public static byte[] template(String name) {
        try {
            return Files.readAllBytes(Path.of("..", "docs", "templates", name));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
