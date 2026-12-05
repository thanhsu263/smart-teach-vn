package com.smartteach.rag.service;

import com.smartteach.rag.dto.ChatMessage;
import com.smartteach.rag.repository.Passage;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Tests and local UI work: quotes the best passage instead of calling an AI. */
@Component
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "fake")
public class FakeAnswerer implements Answerer {

    private static final int QUOTE_LENGTH = 300;

    @Override
    public String answer(KnowledgeBase base, List<ChatMessage> history, String question, List<Passage> passages) {
        Passage best = passages.getFirst();
        String quote = best.content().length() > QUOTE_LENGTH
                ? best.content().substring(0, QUOTE_LENGTH) + "…"
                : best.content();
        return "Theo \"%s\" [1]: %s".formatted(best.title(), quote);
    }
}
