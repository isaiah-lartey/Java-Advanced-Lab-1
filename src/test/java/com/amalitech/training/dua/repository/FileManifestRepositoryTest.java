package com.amalitech.training.dua.repository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FileManifestRepositoryTest {

    @TempDir
    Path tempDir;

    @BeforeEach
    void resetReaderCounts() {
        FileManifestRepository.resetReaderCounts();
    }

    @Test
    void listsOnlyLogFilesInSortedOrder() throws IOException {
        Path second = Files.createFile(tempDir.resolve("b.log"));
        Files.createFile(tempDir.resolve("notes.txt"));
        Path first = Files.createFile(tempDir.resolve("a.log"));

        List<Path> manifests = new FileManifestRepository(tempDir).listManifests();

        assertEquals(List.of(first, second), manifests);
        assertEquals(0, FileManifestRepository.readersOpened());
        assertEquals(0, FileManifestRepository.readersClosed());
    }

    @Test
    void closesReaderWhenLineConsumerThrows() throws IOException {
        Path manifest = tempDir.resolve("manifest.log");
        Files.writeString(manifest, "one line\n");
        FileManifestRepository repository = new FileManifestRepository(tempDir);

        assertThrows(IllegalStateException.class,
                () -> repository.readLines(manifest, line -> {
                    throw new IllegalStateException("consumer failed");
                }));

        assertEquals(1, FileManifestRepository.readersOpened());
        assertEquals(1, FileManifestRepository.readersClosed());
    }

    @Test
    void doesNotCountAReaderWhenOpeningFails() {
        Path missingManifest = tempDir.resolve("missing.log");
        FileManifestRepository repository = new FileManifestRepository(tempDir);

        assertThrows(IOException.class,
                () -> repository.readLines(missingManifest, line -> {
                }));

        assertEquals(0, FileManifestRepository.readersOpened());
        assertEquals(0, FileManifestRepository.readersClosed());
    }
}
