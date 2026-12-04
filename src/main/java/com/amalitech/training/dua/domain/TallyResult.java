package com.amalitech.training.dua.domain;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class TallyResult {

    private final Map<String, Long> totals = new ConcurrentHashMap<>();
    private long overweightContainers = 0;
    private final Set<String> warnings = ConcurrentHashMap.newKeySet();

    public void addWeight(String vessel, long kg) {
        totals.merge(vessel, kg, Long::sum);
    }

    public void countOverweight() {
        overweightContainers = overweightContainers + 1;
    }

    public void addWarning(String msg) {
        warnings.add(msg);
    }

    public int vesselCount() {
        return totals.size();
    }

    public long grandTotal() {
        long grand = 0;
        for (long v : totals.values()) {
            grand += v;
        }
        return grand;
    }

    public long overweightContainers() {
        return overweightContainers;
    }

    public int warningCount() {
        return warnings.size();
    }

    public List<String> firstWarnings(int limit) {
        return warnings.stream().limit(limit).toList();
    }
}