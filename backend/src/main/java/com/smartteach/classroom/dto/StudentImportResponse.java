package com.smartteach.classroom.dto;

import java.util.List;

/**
 * {@code names} are the students found in the file. With {@code dryRun} nothing is saved and
 * {@code students} is empty; otherwise it holds the new students with their one-time access codes.
 */
public record StudentImportResponse(boolean dryRun, List<String> names, List<StudentCodeResponse> students) {
}
