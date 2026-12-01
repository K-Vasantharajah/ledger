package com.kobi.ledger.domain;

import java.util.List;

public record ReconciliationResult(
        List<Match> matches,
        List<StatementLine> unmatchedLines,
        List<LedgerMovement> unmatchedMovements) {

    public ReconciliationResult {
        matches = List.copyOf(matches);
        unmatchedLines = List.copyOf(unmatchedLines);
        unmatchedMovements = List.copyOf(unmatchedMovements);
    }

    public boolean isReconciled() {
        return unmatchedLines.isEmpty() && unmatchedMovements.isEmpty();
    }
}