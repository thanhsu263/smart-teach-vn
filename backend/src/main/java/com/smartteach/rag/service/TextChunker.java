package com.smartteach.rag.service;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits a text into pieces of at most {@link #SIZE} characters, each embedded and found on its own.
 * A piece ends at a paragraph, line or sentence break when there is one in its second half, so it
 * rarely stops mid-sentence, and the next piece repeats about the last {@link #OVERLAP} characters,
 * so a fact on the border is whole in at least one of them.
 */
final class TextChunker {

    static final int SIZE = 1000;
    static final int OVERLAP = 150;
    private static final String[] BREAKS = {"\n\n", "\n", ". ", "? ", "! ", " "};

    private TextChunker() {
    }

    static List<String> split(String text) {
        String clean = text.replace("\r\n", "\n").replaceAll("\n{3,}", "\n\n").strip();
        List<String> chunks = new ArrayList<>();
        int start = 0;
        while (start < clean.length()) {
            int end = Math.min(start + SIZE, clean.length());
            if (end < clean.length()) {
                end = breakBefore(clean, start + SIZE / 2, end);
            }
            String chunk = clean.substring(start, end).strip();
            if (!chunk.isEmpty()) {
                chunks.add(chunk);
            }
            if (end == clean.length()) {
                break;
            }
            // A piece is at least SIZE / 2 long, so the next one still moves forward.
            int next = end - OVERLAP;
            while (next < end && !Character.isWhitespace(clean.charAt(next))) {
                next++;
            }
            start = next;
        }
        return chunks;
    }

    /** The position just after the best break in [from, to], or {@code to} when there is none. */
    private static int breakBefore(String text, int from, int to) {
        for (String mark : BREAKS) {
            int found = text.lastIndexOf(mark, to - mark.length());
            if (found >= from) {
                return found + mark.length();
            }
        }
        return to;
    }
}
