package com.amalitech.training.dua.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsignmentTypesTest {

    @Test
    @DisplayName("Registers every permitted consignment type by code")
    void registersEveryPermittedConsignmentType() throws ReflectiveOperationException {
        for (Class<?> permitted : ConsignmentType.class.getPermittedSubclasses()) {
            ConsignmentType type =
                    (ConsignmentType) permitted.getDeclaredConstructor().newInstance();

            assertEquals(type, ConsignmentTypes.fromCode(type.code()),
                    permitted.getSimpleName() + " is permitted but not registered by code");
        }
    }

    @Test
    @DisplayName("Rejects and identifies an unregistered consignment code")
    void rejectsAnUnregisteredCodeAndNamesIt() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> ConsignmentTypes.fromCode("TRANSHIPMENT"));

        assertTrue(exception.getMessage().contains("TRANSHIPMENT"));
    }
}