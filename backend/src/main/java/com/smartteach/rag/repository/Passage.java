package com.smartteach.rag.repository;

/** A chunk found for a question, with the title of the document it comes from. */
public record Passage(String title, String content) {
}
