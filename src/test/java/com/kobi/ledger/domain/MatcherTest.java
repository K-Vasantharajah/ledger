package com.kobi.ledger.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class MatcherTest {

    private static StatementLine line(String id, String reference, long amount) {
        return new StatementLine(id, LocalDate.of(2026, 11, 13), Direction.CREDIT, amount, reference, "desc");
    }

    private static LedgerMovement movement(long entryId, String key, long amount) {
        return new LedgerMovement(entryId, LocalDate.of(2026, 11, 13), Direction.DEBIT, amount, key, "desc");
    }

    @Test
    void matchesLineToMovementWithSameReference() {
        var l = line("B1", "ALICE-TOPUP", 10_000);
        var m = movement(1, "ALICE-TOPUP", 10_000);

        var result = Matcher.reconcile(List.of(l), List.of(m));

        assertEquals(List.of(new Match(l, m)), result.matches());
        assertTrue(result.isReconciled());
    }

    @Test
    void reportsBothSidesWhenReferencesDiffer() {
        var l = line("B1", "ALICE-TOPUP", 10_000);
        var m = movement(1, "BOB-TOPUP", 10_000);

        var result = Matcher.reconcile(List.of(l), List.of(m));

        assertEquals(List.of(), result.matches());
        assertEquals(List.of(l), result.unmatchedLines());
        assertEquals(List.of(m), result.unmatchedMovements());
    }

    @Test
    void doesNotMatchSameReferenceWithDifferentAmount() {
        var l = line("B1", "ALICE-TOPUP", 10_000);
        var m = movement(1, "ALICE-TOPUP", 20_000);

        var result = Matcher.reconcile(List.of(l), List.of(m));

        assertEquals(List.of(), result.matches());
        assertEquals(List.of(l), result.unmatchedLines());
        assertEquals(List.of(m), result.unmatchedMovements());
    }

    @Test
    void matchesEachMovementAtMostOnce() {
        var l1 = line("B1", "ALICE-TOPUP", 10_000);
        var l2 = line("B2", "ALICE-TOPUP", 10_000);
        var m = movement(1, "ALICE-TOPUP", 10_000);

        var result = Matcher.reconcile(List.of(l1, l2), List.of(m));

        assertEquals(List.of(new Match(l1, m)), result.matches());
        assertEquals(List.of(l2), result.unmatchedLines());
        assertEquals(List.of(), result.unmatchedMovements());
    }

    @Test
    void doesNotMatchSameReferenceInOppositeDirection() {
        var l = new StatementLine("B1", LocalDate.of(2026, 11, 13), Direction.DEBIT,
                10_000, "ALICE-TOPUP", "desc");
        var m = movement(1, "ALICE-TOPUP", 10_000);

        var result = Matcher.reconcile(List.of(l), List.of(m));

        assertTrue(result.matches().isEmpty());
        assertFalse(result.isReconciled());
    }

}