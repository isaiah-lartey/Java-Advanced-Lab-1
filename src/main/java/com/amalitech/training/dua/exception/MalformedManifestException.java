package com.amalitech.training.dua.exception;

import java.nio.file.Path;

public final class MalformedManifestException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public MalformedManifestException(Path file, int lineNumber, String message) {
        super(file + ":" + lineNumber + ": " + message);
    }

    public MalformedManifestException(Path file, int lineNumber, String message, Throwable cause) {
        super(file + ":" + lineNumber + ": " + message, cause);
    }
}