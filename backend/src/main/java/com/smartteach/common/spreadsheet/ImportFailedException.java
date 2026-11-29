package com.smartteach.common.spreadsheet;

import java.util.List;
import lombok.Getter;

/** The file could be read but some rows are wrong. Nothing is saved; every error is reported at once. */
@Getter
public class ImportFailedException extends RuntimeException {

    private final List<RowError> errors;

    public ImportFailedException(List<RowError> errors) {
        super("The file has errors");
        this.errors = List.copyOf(errors);
    }
}
