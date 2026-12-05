package com.smartteach.rag.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class FakeEmbedderTest {

    @Test
    void vectorsHaveUnitLength() {
        assertThat(length(FakeEmbedder.embed("Mã PIN gồm 6 số"))).isCloseTo(1.0, within(1e-5));
        // No words at all still gives a usable vector, never zeros.
        assertThat(length(FakeEmbedder.embed("?!"))).isCloseTo(1.0, within(1e-5));
    }

    @Test
    void textsSharingWordsAreCloser() {
        float[] question = FakeEmbedder.embed("Làm sao cấp lại mã học sinh?");
        float[] related = FakeEmbedder.embed("Bấm Cấp lại mã cạnh tên học sinh");
        float[] unrelated = FakeEmbedder.embed("Giá gói Pro năm");

        assertThat(dot(question, related)).isGreaterThan(dot(question, unrelated));
    }

    private static double length(float[] v) {
        return Math.sqrt(dot(v, v));
    }

    private static double dot(float[] a, float[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) {
            sum += a[i] * b[i];
        }
        return sum;
    }
}
