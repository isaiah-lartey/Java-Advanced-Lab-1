package com.amalitech.training.dua.domain;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

public final class TallyResult {

    private final Map<String, Long> totals = new ConcurrentHashMap<>();
    private final LongAdder overweightContainers = new LongAdder();
    private final Set<String> warnings = ConcurrentHashMap.newKeySet();

    public void addWeight(String vessel, long kg) {
        totals.merge(vessel, kg, Long::sum);
    }

    public void countOverweight() {
        overweightContainers.increment();
    }

    public void addWarning(String msg) {
        warnings.add(msg);
    }

    public int vesselCount() {
        return totals.size();
    }

    public Map<String, Long> vesselTotals() {
        return Map.copyOf(totals);
    }

    public long grandTotal() {
        long grand = 0;
        for (long v : totals.values()) {
            grand += v;
        }
        return grand;
    }

    public long overweightContainers() {
        return overweightContainers.sum();
    }

    public int warningCount() {
        return warnings.size();
    }

    public Set<String> warningMessages() {
        return Set.copyOf(warnings);
    }

    public List<String> firstWarnings(int limit) {
        return warnings.stream().limit(limit).toList();
    }
}