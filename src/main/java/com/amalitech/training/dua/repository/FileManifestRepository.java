package com.amalitech.training.dua.repository;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

public class FileManifestRepository implements ManifestRepository {

    // Counts every log reader opened and closed. The stress mode reports them.
    // (Test instrumentation in production code, defect #14, moved later.)
    private static final AtomicInteger READERS_OPENED = new AtomicInteger();
    private static final AtomicInteger READERS_CLOSED = new AtomicInteger();

    private final Path dataDir;

    public FileManifestRepository(Path dataDir) {
        this.dataDir = dataDir;
    }

    @Override
    public List<Path> listManifests() throws IOException {
        List<Path> out = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dataDir, "*.log")) {
            for (Path p : ds) {
                out.add(p);
            }
        }
        out.sort(Comparator.naturalOrder());
        return out;
    }

    @Override
    public void readLines(Path manifest, Consumer<String> lineConsumer) throws IOException {
        try (BufferedReader reader = open(manifest)) {
            String line;
            while ((line = reader.readLine()) != null) {
                lineConsumer.accept(line);
            }
        }
    }

    private BufferedReader open(Path manifest) throws IOException {
        BufferedReader reader = new BufferedReader(new FileReader(manifest.toFile())) {
            @Override
            public void close() throws IOException {
                READERS_CLOSED.incrementAndGet();
                super.close();
            }
        };
        // Counted only now: a failed open above throws before a reader exists.
        READERS_OPENED.incrementAndGet();
        return reader;
    }

    public static void resetReaderCounts() {
        READERS_OPENED.set(0);
        READERS_CLOSED.set(0);
    }

    public static int readersOpened() {
        return READERS_OPENED.get();
    }

    public static int readersClosed() {
        return READERS_CLOSED.get();
    }
}