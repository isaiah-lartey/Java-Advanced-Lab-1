package com.amalitech.training.dua.exception;

public final class NoManifestsFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public NoManifestsFoundException() {
        super("No manifest files found");
    }
}