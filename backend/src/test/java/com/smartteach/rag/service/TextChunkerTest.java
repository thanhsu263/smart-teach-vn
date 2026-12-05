package com.smartteach.rag.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class TextChunkerTest {

    @Test
    void shortTextIsOnePiece() {
        assertThat(TextChunker.split("  Một đoạn ngắn.  ")).containsExactly("Một đoạn ngắn.");
    }

    @Test
    void blankTextHasNoPieces() {
        assertThat(TextChunker.split(" \n\n ")).isEmpty();
    }

    @Test
    void longTextIsCutAtSentencesWithOverlap() {
        String sentence = "Câu số %d nói về một ý trong bài học. ";
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < 100; i++) {
            text.append(sentence.formatted(i));
        }

        List<String> pieces = TextChunker.split(text.toString());

        assertThat(pieces).hasSizeGreaterThan(3);
        // Every piece but the last is at least half full and ends with a whole sentence.
        assertThat(pieces.subList(0, pieces.size() - 1)).allSatisfy(piece -> {
            assertThat(piece.length()).isBetween(TextChunker.SIZE / 2 - TextChunker.OVERLAP, TextChunker.SIZE);
            assertThat(piece).endsWith(".");
        });
        // The start of each piece repeats the end of the one before.
        for (int i = 1; i < pieces.size(); i++) {
            String firstWords = pieces.get(i).substring(0, 20);
            assertThat(pieces.get(i - 1)).contains(firstWords);
        }
        assertThat(pieces.getLast()).endsWith("Câu số 99 nói về một ý trong bài học.");
    }

    @Test
    void prefersParagraphBreaks() {
        String paragraph = "a".repeat(700);
        List<String> pieces = TextChunker.split(paragraph + "\r\n\r\n\r\n\r\n" + "b".repeat(700));

        assertThat(pieces.getFirst()).isEqualTo(paragraph);
        assertThat(pieces.getLast()).isEqualTo("b".repeat(700));
    }

    @Test
    void textWithoutSpacesIsCutAtTheLimit() {
        List<String> pieces = TextChunker.split("x".repeat(2500));

        assertThat(pieces.getFirst()).hasSize(TextChunker.SIZE);
        assertThat(String.join("", pieces).length()).isGreaterThanOrEqualTo(2500);
    }
}
