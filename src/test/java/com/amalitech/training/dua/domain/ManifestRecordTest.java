package com.amalitech.training.dua.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ManifestRecordTest {

    @Test
    @DisplayName("Rejects a zero-weight manifest record")
    void refusesAZeroWeight() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> new ManifestRecord("VESSEL_1", "CONT_1", new DomesticConsignment(), 0));

        assertTrue(exception.getMessage().contains("greater than zero: 0"));
    }

    @Test
    @DisplayName("Rejects a blank container ID")
    void refusesABlankContainerId() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> new ManifestRecord("VESSEL_1", " ", new ExportConsignment(), 1_000));

        assertTrue(exception.getMessage().contains("container ID"));
    }

    @Test
    @DisplayName("Rejects a null vessel")
    void refusesANullVessel() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new ManifestRecord(null, "CONT_1", new DomesticConsignment(), 1_000));

        assertTrue(exception.getMessage().contains("vessel"));
    }

    @Test
    @DisplayName("Rejects a null consignment type")
    void refusesANullType() {
        NullPointerException exception = assertThrows(
                NullPointerException.class,
                () -> new ManifestRecord("VESSEL_1", "CONT_1", null, 1_000));

        assertEquals("type", exception.getMessage());
    }

    @Test
    @DisplayName("Rejects a negative-weight manifest record")
    void refusesANegativeWeight() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new ManifestRecord("VESSEL_1", "CONT_1", new DomesticConsignment(), -5));

        assertTrue(exception.getMessage().contains("greater than zero: -5"));
    }
}