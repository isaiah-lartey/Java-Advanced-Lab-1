package com.amalitech.training.dua.repository;

import com.amalitech.training.dua.tools.CountingFileManifestRepository;
import org.junit.jupiter.api.DisplayName;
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

    @Test
    @DisplayName("Lists only log files in sorted order")
    void listsOnlyLogFilesInSortedOrder() throws IOException {
        Path second = Files.createFile(tempDir.resolve("b.log"));
        Files.createFile(tempDir.resolve("notes.txt"));
        Path first = Files.createFile(tempDir.resolve("a.log"));

        CountingFileManifestRepository repository = new CountingFileManifestRepository(tempDir);
        List<Path> manifests = repository.listManifests();

        assertEquals(List.of(first, second), manifests);
        assertEquals(0, repository.readersOpened());
        assertEquals(0, repository.readersClosed());
    }

    @Test
    @DisplayName("Closes the reader when line processing fails")
    void closesReaderWhenLineConsumerThrows() throws IOException {
        Path manifest = tempDir.resolve("manifest.log");
        Files.writeString(manifest, "one line\n");
        CountingFileManifestRepository repository = new CountingFileManifestRepository(tempDir);

        assertThrows(IllegalStateException.class,
                () -> repository.readLines(manifest, line -> {
                    throw new IllegalStateException("consumer failed");
                }));

        assertEquals(1, repository.readersOpened());
        assertEquals(1, repository.readersClosed());
    }

    @Test
    @DisplayName("Does not count a reader when opening fails")
    void doesNotCountAReaderWhenOpeningFails() {
        Path missingManifest = tempDir.resolve("missing.log");
        CountingFileManifestRepository repository = new CountingFileManifestRepository(tempDir);

        assertThrows(IOException.class,
                () -> repository.readLines(missingManifest, line -> {
                }));

        assertEquals(0, repository.readersOpened());
        assertEquals(0, repository.readersClosed());
    }
}
