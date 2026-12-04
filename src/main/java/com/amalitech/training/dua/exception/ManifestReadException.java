package com.amalitech.training.dua.exception;

import java.io.IOException;
import java.nio.file.Path;

public final class ManifestReadException extends Exception {

    private static final long serialVersionUID = 1L;

    public ManifestReadException(Path manifest, IOException cause) {
        super("Could not read manifest " + manifest + ": " + cause.getMessage(), cause);
    }
}
