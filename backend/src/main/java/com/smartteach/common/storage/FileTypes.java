package com.smartteach.common.storage;

import java.util.Arrays;
import java.util.Set;

/**
 * The real type of a file, read from its first bytes ("magic numbers"). The Content-Type sent by
 * the browser comes from the file name, so a renamed .exe would claim to be a PDF.
 */
public final class FileTypes {

    public static final String JPEG = "image/jpeg";
    public static final String PNG = "image/png";
    public static final String WEBP = "image/webp";
    public static final String PDF = "application/pdf";
    public static final Set<String> ALLOWED = Set.of(JPEG, PNG, WEBP, PDF);
    /** Enough bytes for every signature below (WEBP needs 12). */
    public static final int HEADER_LENGTH = 12;

    private static final byte[] JPEG_START = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_START = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] PDF_START = {'%', 'P', 'D', 'F', '-'};
    private static final byte[] RIFF = {'R', 'I', 'F', 'F'};
    private static final byte[] WEBP_MARK = {'W', 'E', 'B', 'P'};

    private FileTypes() {
    }

    /** One of {@link #ALLOWED}, or null when the bytes match none of them. */
    public static String detect(byte[] header) {
        if (startsWith(header, 0, JPEG_START)) {
            return JPEG;
        }
        if (startsWith(header, 0, PNG_START)) {
            return PNG;
        }
        if (startsWith(header, 0, PDF_START)) {
            return PDF;
        }
        // RIFF, 4 bytes of length, then the format name.
        if (startsWith(header, 0, RIFF) && startsWith(header, 8, WEBP_MARK)) {
            return WEBP;
        }
        return null;
    }

    private static boolean startsWith(byte[] data, int offset, byte[] prefix) {
        return data.length >= offset + prefix.length
                && Arrays.equals(data, offset, offset + prefix.length, prefix, 0, prefix.length);
    }
}
