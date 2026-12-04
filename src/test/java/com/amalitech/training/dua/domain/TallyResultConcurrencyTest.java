package com.amalitech.training.dua.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TallyResultConcurrencyTest {

    private static final int THREADS = 8;
    private static final int UPDATES_PER_THREAD = 50_000;
    private static final long TOTAL_UPDATES = (long) THREADS * UPDATES_PER_THREAD;

    @Test
    @DisplayName("Accumulates shared vessel totals without losing concurrent updates")
    void addWeightLosesNoKilogramsWhenThreadsShareOneVessel() throws Exception {
        TallyResult result = new TallyResult();

        runOnAllThreads(thread -> {
            for (int update = 0; update < UPDATES_PER_THREAD; update++) {
                result.addWeight("VESSEL_SHARED", 1);
            }
        });

        assertEquals(TOTAL_UPDATES, result.vesselTotals().get("VESSEL_SHARED"));
    }

    @Test
    @DisplayName("Counts every concurrent overweight increment")
    void countOverweightLosesNoIncrements() throws Exception {
        TallyResult result = new TallyResult();

        runOnAllThreads(thread -> {
            for (int update = 0; update < UPDATES_PER_THREAD; update++) {
                result.countOverweight();
            }
        });

        assertEquals(TOTAL_UPDATES, result.overweightContainers());
    }

    @Test
    @DisplayName("Retains every distinct warning added concurrently")
    void addWarningKeepsEveryDistinctMessage() throws Exception {
        TallyResult result = new TallyResult();

        runOnAllThreads(thread -> {
            for (int update = 0; update < UPDATES_PER_THREAD; update++) {
                result.addWarning("flag " + thread + "-" + update);
            }
        });

        assertEquals(TOTAL_UPDATES, result.warningCount());
    }

    @Test
    @DisplayName("Stores identical concurrent warnings only once")
    void addWarningStoresRepeatedMessageOnce() throws Exception {
        TallyResult result = new TallyResult();

        runOnAllThreads(thread -> {
            for (int update = 0; update < UPDATES_PER_THREAD; update++) {
                result.addWarning("same flag");
            }
        });

        assertEquals(1, result.warningCount());
    }

    // All threads wait at the latch so they start together and contend for the same data.
    private static void runOnAllThreads(IntConsumer work) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<?>> futures = new ArrayList<>();
            for (int thread = 0; thread < THREADS; thread++) {
                int threadNumber = thread;
                futures.add(pool.submit(() -> {
                    start.await();
                    work.accept(threadNumber);
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get();
            }
        } finally {
            pool.shutdownNow();
        }
    }
}