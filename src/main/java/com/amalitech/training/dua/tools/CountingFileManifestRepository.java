package com.amalitech.training.dua.tools;

import com.amalitech.training.dua.repository.FileManifestRepository;

import java.io.FilterReader;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

public final class CountingFileManifestRepository extends FileManifestRepository {

    private final AtomicInteger readersOpened = new AtomicInteger();
    private final AtomicInteger readersClosed = new AtomicInteger();

    public CountingFileManifestRepository(Path dataDir) {
        super(dataDir);
    }

    @Override
    protected Reader openReader(Path manifest) throws IOException {
        Reader reader = super.openReader(manifest);
        readersOpened.incrementAndGet();
        return new FilterReader(reader) {
            @Override
            public void close() throws IOException {
                try {
                    super.close();
                } finally {
                    readersClosed.incrementAndGet();
                }
            }
        };
    }

    public int readersOpened() {
        return readersOpened.get();
    }

    public int readersClosed() {
        return readersClosed.get();
    }
}
