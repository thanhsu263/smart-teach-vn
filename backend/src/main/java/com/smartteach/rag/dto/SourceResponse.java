package com.smartteach.rag.dto;

/** One source of an answer: its number in the answer, the document's title and the start of the passage. */
public record SourceResponse(int number, String title, String excerpt) {
}
