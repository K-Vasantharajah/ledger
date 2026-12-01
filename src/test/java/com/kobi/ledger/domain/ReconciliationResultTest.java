package com.kobi.ledger.domain;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReconciliationResultTest {

    @Test
    void resultWithNoBreaksIsReconciled() {
        var result = new ReconciliationResult(List.of(), List.of(), List.of());
        assertTrue(result.isReconciled());
    }

    @Test
    void resultWithUnmatchedLineIsNotReconciled() {
        var line = new StatementLine("BANK-001", LocalDate.of(2026, 11, 30), Direction.CREDIT,
                2_000, null, "UNKNOWN PAYER");
        var result = new ReconciliationResult(List.of(), List.of(line), List.of());
        assertFalse(result.isReconciled());
    }
}