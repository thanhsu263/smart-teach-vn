package com.smartteach.common.spreadsheet;

import java.util.List;

/** A row that has at least one filled cell. {@code number} is the row number as Excel shows it. */
public record SheetRow(int number, List<String> cells) {

    /** The trimmed text of a cell, or "" when the row is shorter. */
    public String cell(int index) {
        return index < cells.size() ? cells.get(index) : "";
    }
}
