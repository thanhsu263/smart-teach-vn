package com.smartteach.rag.service;

import com.smartteach.common.exception.ApiException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.ZipInputStream;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;

/** The plain text of an uploaded .txt, .md or .docx file. */
final class DocumentTextExtractor {

    /** A real .docx holds a few dozen files that unzip to a few MB; more is a zip bomb. */
    static final int MAX_ZIP_ENTRIES = 300;
    static final long MAX_UNZIPPED_BYTES = 30L * 1024 * 1024;
    private static final char BOM = 0xFEFF;

    private DocumentTextExtractor() {
    }

    static String extract(String fileName, byte[] content) {
        String name = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        if (name.endsWith(".txt") || name.endsWith(".md")) {
            return utf8(content);
        }
        if (name.endsWith(".docx")) {
            return docx(content);
        }
        throw ApiException.badRequest("Upload a .txt, .md or .docx file, or paste the text");
    }

    private static String utf8(byte[] content) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(content))
                    .toString();
            return !text.isEmpty() && text.charAt(0) == BOM ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            throw ApiException.badRequest("The file is not UTF-8 text; save it as UTF-8 or paste the text");
        }
    }

    private static String docx(byte[] content) {
        checkUnzippedSize(content);
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(content));
             XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
            return extractor.getText();
        } catch (IOException | RuntimeException e) {
            throw notDocx();
        }
    }

    /** Counts the unzipped bytes before POI opens the file, so a small upload cannot fill the memory. */
    private static void checkUnzippedSize(byte[] content) {
        long total = 0;
        int entries = 0;
        byte[] buffer = new byte[8192];
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content))) {
            while (zip.getNextEntry() != null) {
                if (++entries > MAX_ZIP_ENTRIES) {
                    throw notDocx();
                }
                for (int n = zip.read(buffer); n > 0; n = zip.read(buffer)) {
                    total += n;
                    if (total > MAX_UNZIPPED_BYTES) {
                        throw notDocx();
                    }
                }
            }
        } catch (IOException e) {
            throw notDocx();
        }
        if (entries == 0) {
            throw notDocx();
        }
    }

    private static ApiException notDocx() {
        return ApiException.badRequest("This is not a Word (.docx) file we can read");
    }
}
