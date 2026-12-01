package com.smartteach.quiz.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class TagsTest {

    @Test
    void tagIsTrimmedLowercasedAndInnerSpacesCollapsed() {
        assertThat(Tags.normalize("  Lớp   10 ")).isEqualTo("lớp 10");
        assertThat(Tags.normalize("ĐỊA LÝ")).isEqualTo("địa lý");
    }

    @Test
    void duplicatesAndBlanksAreDroppedKeepingTheFirstOrder() {
        assertThat(Tags.normalize(List.of("Toán", " lớp 10", "toán", "  ", "LỚP 10")))
                .containsExactly("toán", "lớp 10");
    }
}
