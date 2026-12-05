package com.smartteach.rag.service;

import com.smartteach.rag.dto.ChatMessage;
import com.smartteach.rag.repository.Passage;
import java.util.List;

/** Writes the chatbot's reply from the passages found for the question (the "generation" in RAG). */
public interface Answerer {

    /**
     * @param history  earlier messages, oldest first, starting with the user's
     * @param passages never empty; the answer cites them as [1], [2]... in this order
     */
    String answer(KnowledgeBase base, List<ChatMessage> history, String question, List<Passage> passages);
}
