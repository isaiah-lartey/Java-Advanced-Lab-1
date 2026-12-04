package com.amalitech.training.dua.repository;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

public interface ManifestRepository {

    List<Path> listManifests() throws IOException;

    /**
     * Passes every line of the manifest to the consumer, in file order. The underlying
     * reader is closed before this method returns, also when the consumer throws.
     */
    void readLines(Path manifest, Consumer<String> lineConsumer) throws IOException;
}