package com.smartteach.quiz.service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** "  Hình  Học " and "hình học" are the same tag, so filtering by tag finds both. */
public final class Tags {

    private Tags() {
    }

    public static String normalize(String tag) {
        return tag.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    /** Normalized, blanks dropped, duplicates removed, first-seen order kept. */
    public static List<String> normalize(List<String> tags) {
        Set<String> result = new LinkedHashSet<>();
        for (String tag : tags) {
            String normalized = normalize(tag);
            if (!normalized.isEmpty()) {
                result.add(normalized);
            }
        }
        return List.copyOf(result);
    }
}
