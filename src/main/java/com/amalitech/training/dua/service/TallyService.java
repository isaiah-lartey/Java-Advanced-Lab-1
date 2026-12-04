package com.amalitech.training.dua.service;

import com.amalitech.training.dua.config.TallyConfig;
import com.amalitech.training.dua.domain.TallyResult;
import com.amalitech.training.dua.repository.ManifestRepository;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class TallyService {

    private final ManifestRepository repository;

    public TallyService(ManifestRepository repository) {
        this.repository = repository;
    }

    public TallyResult tally(int threads)
            throws IOException, InterruptedException, ExecutionException, TimeoutException {
        TallyResult result = new TallyResult();
        ManifestProcessor processor = new ManifestProcessor(repository, result);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<?>> futures = new ArrayList<>();

        try {
            for (Path f : repository.listManifests()) {
                futures.add(pool.submit(() -> processor.process(f)));
            }
            pool.shutdown();

            if (!pool.awaitTermination(TallyConfig.TIMEOUT_MINUTES, TimeUnit.MINUTES)) {
                throw new TimeoutException("Tally workers did not finish within "
                        + TallyConfig.TIMEOUT_MINUTES + " minutes");
            }

            for (Future<?> future : futures) {
                future.get();
            }
            return result;
        } finally {
            if (!pool.isTerminated()) {
                pool.shutdownNow();
            }
        }
    }
}