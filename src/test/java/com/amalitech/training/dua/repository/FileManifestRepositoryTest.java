package com.amalitech.training.dua.repository;

import com.amalitech.training.dua.tools.CountingFileManifestRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.MalformedInputException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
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

    @Test
    @DisplayName("Reads UTF-8 manifest content consistently")
    void readsUtf8ManifestContent() throws IOException {
        Path manifest = tempDir.resolve("utf8.log");
        Files.writeString(manifest, "VESSEL_É,CONT_1,DOMESTIC,100\n");
        FileManifestRepository repository = new FileManifestRepository(tempDir);
        List<String> lines = new ArrayList<>();

        repository.readLines(manifest, lines::add);

        assertEquals(List.of("VESSEL_É,CONT_1,DOMESTIC,100"), lines);
    }

    @Test
    @DisplayName("Rejects malformed UTF-8 manifest content")
    void rejectsMalformedUtf8ManifestContent() throws IOException {
        Path manifest = tempDir.resolve("invalid-utf8.log");
        Files.write(manifest, new byte[] {(byte) 0xFF});
        FileManifestRepository repository = new FileManifestRepository(tempDir);

        assertThrows(MalformedInputException.class,
                () -> repository.readLines(manifest, line -> {
                }));
    }
}
