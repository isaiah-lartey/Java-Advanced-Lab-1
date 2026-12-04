package com.amalitech.training.dua.service;

import com.amalitech.training.dua.config.TallyConfig;
import com.amalitech.training.dua.domain.TallyResult;
import com.amalitech.training.dua.repository.ManifestRepository;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class TallyService {

    private final ManifestRepository repository;

    public TallyService(ManifestRepository repository) {
        this.repository = repository;
    }

    public TallyResult tally(int threads) throws IOException, InterruptedException {
        TallyResult result = new TallyResult();
        ManifestProcessor processor = new ManifestProcessor(repository, result);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        for (Path f : repository.listManifests()) pool.execute(() -> processor.process(f));
        pool.shutdown();
        pool.awaitTermination(TallyConfig.TIMEOUT_MINUTES, TimeUnit.MINUTES);
        return result;
    }
}