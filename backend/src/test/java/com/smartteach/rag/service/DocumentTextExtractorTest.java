package com.smartteach.rag.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.smartteach.common.exception.ApiException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;

class DocumentTextExtractorTest {

    @Test
    void readsUtf8TextWithoutTheBom() {
        byte[] content = "\uFEFFQuy chế thi học kỳ".getBytes(StandardCharsets.UTF_8);

        assertThat(DocumentTextExtractor.extract("Quy-che.TXT", content)).isEqualTo("Quy chế thi học kỳ");
        assertThat(DocumentTextExtractor.extract("note.md", "# Ghi chú".getBytes(StandardCharsets.UTF_8)))
                .isEqualTo("# Ghi chú");
    }

    @Test
    void refusesTextThatIsNotUtf8() {
        // "Hà Nội" in windows-1258, the old Vietnamese code page.
        byte[] content = {'H', (byte) 0xE0, ' ', 'N', 'o', (byte) 0xD2, 'i'};

        assertThatThrownBy(() -> DocumentTextExtractor.extract("a.txt", content))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("UTF-8");
    }

    @Test
    void readsTheTextOfAWordFile() throws IOException {
        byte[] content;
        try (XWPFDocument document = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText("Giáo án Toán 10");
            document.createParagraph().createRun().setText("Bài 1: Mệnh đề");
            document.write(out);
            content = out.toByteArray();
        }

        assertThat(DocumentTextExtractor.extract("giao-an.docx", content))
                .contains("Giáo án Toán 10")
                .contains("Bài 1: Mệnh đề");
    }

    @Test
    void refusesFilesThatAreNotWord() {
        byte[] text = "không phải zip".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> DocumentTextExtractor.extract("fake.docx", text))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining(".docx");
    }

    @Test
    void stopsAZipBombBeforeOpeningIt() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("word/document.xml"));
            byte[] zeros = new byte[1024 * 1024];
            for (long written = 0; written <= DocumentTextExtractor.MAX_UNZIPPED_BYTES; written += zeros.length) {
                zip.write(zeros);
            }
            zip.closeEntry();
        }

        assertThat(bytes.size()).isLessThan(1024 * 1024);
        assertThatThrownBy(() -> DocumentTextExtractor.extract("bomb.docx", bytes.toByteArray()))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void refusesOtherFileTypes() {
        assertThatThrownBy(() -> DocumentTextExtractor.extract("de-thi.pdf", new byte[] {'%', 'P', 'D', 'F'}))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining(".txt, .md or .docx");
    }
}
