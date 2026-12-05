package com.smartteach.rag.service;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Tests and local UI work, without network or API key: each word is hashed to one of the 1024
 * dimensions, so texts that share words end up close. Crude, but enough to test retrieval.
 */
@Component
@ConditionalOnProperty(name = "app.rag.embeddings", havingValue = "fake")
public class FakeEmbedder implements Embedder {

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+");

    @Override
    public String model() {
        return "fake";
    }

    @Override
    public List<float[]> embedDocuments(List<String> texts) {
        return texts.stream().map(FakeEmbedder::embed).toList();
    }

    @Override
    public float[] embedQuery(String text) {
        return embed(text);
    }

    static float[] embed(String text) {
        float[] vector = new float[DIMENSION];
        Matcher words = WORD.matcher(text.toLowerCase(Locale.ROOT));
        while (words.find()) {
            vector[Math.floorMod(words.group().hashCode(), DIMENSION)] += 1;
        }
        double sumOfSquares = 0;
        for (float value : vector) {
            sumOfSquares += value * value;
        }
        if (sumOfSquares == 0) {
            // The cosine distance to a zero vector is undefined (NaN in pgvector).
            vector[0] = 1;
            return vector;
        }
        float length = (float) Math.sqrt(sumOfSquares);
        for (int i = 0; i < vector.length; i++) {
            vector[i] /= length;
        }
        return vector;
    }
}
