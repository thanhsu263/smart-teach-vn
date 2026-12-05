package com.smartteach.rag.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.smartteach.rag.config.RagProperties;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Voyage AI's embeddings API. Documents and questions are sent with a different
 * {@code input_type}, which Voyage uses to make retrieval more accurate.
 */
@Component
@ConditionalOnProperty(name = "app.rag.embeddings", havingValue = "voyage")
public class VoyageEmbedder implements Embedder {

    private static final String URL = "https://api.voyageai.com/v1/embeddings";
    /** Voyage takes up to 1000 texts per call; smaller batches stay far below its tokens-per-call limit. */
    private static final int BATCH = 128;

    private final RestClient client;
    private final String model;

    public VoyageEmbedder(RagProperties properties) {
        if (properties.voyageApiKey() == null || properties.voyageApiKey().isBlank()) {
            throw new IllegalStateException("app.rag.embeddings=voyage needs VOYAGE_API_KEY");
        }
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(30));
        this.client = RestClient.builder()
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.voyageApiKey())
                .build();
        this.model = properties.embeddingModel();
    }

    @Override
    public String model() {
        return model;
    }

    @Override
    public List<float[]> embedDocuments(List<String> texts) {
        List<float[]> vectors = new ArrayList<>();
        for (int from = 0; from < texts.size(); from += BATCH) {
            vectors.addAll(call(texts.subList(from, Math.min(from + BATCH, texts.size())), "document"));
        }
        return vectors;
    }

    @Override
    public float[] embedQuery(String text) {
        return call(List.of(text), "query").getFirst();
    }

    private List<float[]> call(List<String> texts, String inputType) {
        Map<String, Object> body = Map.of(
                "input", texts,
                "model", model,
                "input_type", inputType,
                "output_dimension", DIMENSION);
        EmbeddingsResponse response = client.post()
                .uri(URL)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(EmbeddingsResponse.class);
        if (response == null || response.data() == null || response.data().size() != texts.size()) {
            throw new IllegalStateException("Voyage returned a wrong number of embeddings");
        }
        return response.data().stream()
                .sorted(Comparator.comparingInt(Embedding::index))
                .map(Embedding::embedding)
                .toList();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record EmbeddingsResponse(List<Embedding> data) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Embedding(int index, float[] embedding) {
    }
}
