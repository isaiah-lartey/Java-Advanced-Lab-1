package com.amalitech.training.dua.domain;

public record OverweightFlag(
        String containerId,
        String vessel,
        long weightKg,
        ConsignmentType type) {

    public String message() {
        return "Overweight: " + containerId + " on " + vessel + ", " + weightKg
                + " kg (" + type.limitLabel() + " limit " + type.limitKg() + ")";
    }
}
