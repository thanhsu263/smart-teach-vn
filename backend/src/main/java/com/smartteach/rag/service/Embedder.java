package com.smartteach.rag.service;

import java.util.List;

/** Turns text into vectors: the closer two meanings, the smaller the cosine distance. */
public interface Embedder {

    /** Must match the {@code vector(1024)} column in V14. */
    int DIMENSION = 1024;

    /** Stored with each document, because vectors of different models cannot be compared. */
    String model();

    List<float[]> embedDocuments(List<String> texts);

    float[] embedQuery(String text);
}
