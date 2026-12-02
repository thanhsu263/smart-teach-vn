package com.smartteach.ai.service;

/** The provider gave no usable drafts; the message is shown to the teacher. */
public class GenerationFailedException extends RuntimeException {

    public GenerationFailedException(String message) {
        super(message);
    }
}
