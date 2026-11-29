package com.smartteach.common.spreadsheet;

/** One problem in an uploaded file: {@code row} is the row number as Excel shows it (1 = first row). */
public record RowError(int row, String field, String message) {
}
