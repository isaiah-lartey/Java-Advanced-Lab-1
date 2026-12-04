package com.amalitech.training.dua.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsignmentTypeTest {

    @Test
    @DisplayName("Does not flag a domestic consignment at its limit")
    void domesticAtLimitIsNotOverweight() {
        assertFalse(new DomesticConsignment().isOverweight(28_000));
    }

    @Test
    @DisplayName("Flags a domestic consignment one kilogram over its limit")
    void domesticOneKilogramOverLimitIsOverweight() {
        assertTrue(new DomesticConsignment().isOverweight(28_001));
    }

    @Test
    @DisplayName("Does not flag an export consignment at its limit")
    void exportAtLimitIsNotOverweight() {
        assertFalse(new ExportConsignment().isOverweight(26_000));
    }

    @Test
    @DisplayName("Flags an export consignment one kilogram over its limit")
    void exportOneKilogramOverLimitIsOverweight() {
        assertTrue(new ExportConsignment().isOverweight(26_001));
    }
}
