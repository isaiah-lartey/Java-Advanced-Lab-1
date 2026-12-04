package com.amalitech.training.dua.service;

import com.amalitech.training.dua.config.TallyConfig;
import com.amalitech.training.dua.domain.ManifestTally;
import com.amalitech.training.dua.domain.TallyResult;
import com.amalitech.training.dua.exception.NoManifestsFoundException;
import com.amalitech.training.dua.exception.TallyIncompleteException;
import com.amalitech.training.dua.repository.ManifestRepository;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class TallyService {

    private final ManifestRepository repository;
    private final long timeout;
    private final TimeUnit timeoutUnit;

    public TallyService(ManifestRepository repository) {
        this(repository, TallyConfig.TIMEOUT_MINUTES, TimeUnit.MINUTES);
    }

    TallyService(ManifestRepository repository, long timeout, TimeUnit timeoutUnit) {
        this.repository = repository;
        this.timeout = timeout;
        this.timeoutUnit = timeoutUnit;
    }

    public TallyResult tally(int threads)
            throws IOException, InterruptedException, TimeoutException, TallyIncompleteException {
        if (threads < 1) {
            throw new IllegalArgumentException("Thread count must be at least 1");
        }

        List<Path> manifests = repository.listManifests();
        if (manifests.isEmpty()) {
            throw new NoManifestsFoundException();
        }

        TallyResult result = new TallyResult();
        ManifestProcessor processor = new ManifestProcessor(repository);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<ManifestTally>> futures = new ArrayList<>();

        try {
            for (Path manifest : manifests) {
                futures.add(pool.submit(() -> processor.process(manifest)));
            }
            pool.shutdown();

            if (!pool.awaitTermination(timeout, timeoutUnit)) {
                throw new TimeoutException("Tally workers did not finish within "
                        + timeout + " " + timeoutUnit.toString().toLowerCase(Locale.ROOT));
            }

            List<Throwable> failures = new ArrayList<>();
            for (int index = 0; index < futures.size(); index++) {
                try {
                    result.merge(futures.get(index).get());
                } catch (ExecutionException exception) {
                    failures.add(exception.getCause() == null ? exception : exception.getCause());
                } catch (CancellationException exception) {
                    failures.add(new TimeoutException(
                            "Tally task was cancelled for " + manifests.get(index)));
                }
            }
            if (!failures.isEmpty()) {
                throw new TallyIncompleteException(failures.size(), manifests.size(), failures);
            }
            return result;
        } finally {
            if (!pool.isTerminated()) {
                pool.shutdownNow();
            }
        }
    }
}