package com.smartteach.rag.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings under {@code app.rag}. {@code embeddings} is {@code voyage} (Voyage AI, needs
 * {@code voyageApiKey}), {@code fake} (tests, local UI work) or empty (chatbots off). The answers
 * are written by the provider in {@code app.ai.provider}, so both must be set.
 */
@ConfigurationProperties("app.rag")
public record RagProperties(
        String embeddings,
        String voyageApiKey,
        String embeddingModel,
        int maxDocuments,
        int maxDocumentChars,
        int topK) {

    public RagProperties {
        embeddings = embeddings == null ? "" : embeddings.trim();
    }
}
