package com.smartteach.ai.service;

/** Pasted text or the bytes of a PDF; exactly one is set. */
public record SourceMaterial(String text, byte[] pdf) {

    public static SourceMaterial ofText(String text) {
        return new SourceMaterial(text, null);
    }

    public static SourceMaterial ofPdf(byte[] pdf) {
        return new SourceMaterial(null, pdf);
    }

    public boolean isPdf() {
        return pdf != null;
    }
}
