package com.amalitech.training.dua.repository;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

public class FileManifestRepository implements ManifestRepository {

    private final Path dataDir;

    public FileManifestRepository(Path dataDir) {
        this.dataDir = dataDir;
    }

    @Override
    public List<Path> listManifests() throws IOException {
        List<Path> out = new ArrayList<>();
        try (DirectoryStream<Path> manifestPaths = Files.newDirectoryStream(dataDir, "*.log")) {
            for (Path manifest : manifestPaths) {
                out.add(manifest);
            }
        }
        out.sort(Comparator.naturalOrder());
        return out;
    }

    @Override
    public void readLines(Path manifest, Consumer<String> lineConsumer) throws IOException {
        try (BufferedReader reader = new BufferedReader(openReader(manifest))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lineConsumer.accept(line);
            }
        }
    }

    protected Reader openReader(Path manifest) throws IOException {
        return Files.newBufferedReader(manifest, StandardCharsets.UTF_8);
    }
}