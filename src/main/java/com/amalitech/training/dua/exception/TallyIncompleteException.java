package com.amalitech.training.dua.exception;

import java.util.List;

public final class TallyIncompleteException extends Exception {

    private static final long serialVersionUID = 1L;
    private final List<Throwable> failures;

    public TallyIncompleteException(String message) {
        super(message);
        failures = List.of();
    }

    public TallyIncompleteException(
            int failedManifests,
            int totalManifests,
            List<Throwable> failures) {
        super(failedManifests + " of " + totalManifests
                + " manifests failed; the tally is incomplete");
        this.failures = List.copyOf(failures);
        this.failures.forEach(this::addSuppressed);
    }

    public List<Throwable> failures() {
        return failures;
    }
}
