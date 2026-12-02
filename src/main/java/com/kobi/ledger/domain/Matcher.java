package com.kobi.ledger.domain;

import java.util.ArrayList;
import java.util.List;

public final class Matcher {

    private Matcher() {
    }

    public static ReconciliationResult reconcile(List<StatementLine> lines, List<LedgerMovement> movements) {
        var remaining = new ArrayList<>(movements);
        var matches = new ArrayList<Match>();
        var unmatchedLines = new ArrayList<StatementLine>();

        for (StatementLine line : lines) {
            LedgerMovement match = null;
            for (LedgerMovement movement : remaining) {
                if (referenceMatch(line, movement)) {
                    match = movement;
                    break;
                }
            }
            if (match != null) {
                matches.add(new Match(line, match));
                remaining.remove(match);
            } else {
                unmatchedLines.add(line);
            }
        }
        return new ReconciliationResult(matches, unmatchedLines, remaining);
    }

    private static boolean referenceMatch(StatementLine line, LedgerMovement movement) {
        return line.reference() != null
                && line.reference().equals(movement.idempotencyKey())
                && line.amountPence() == movement.amountPence()
                && line.ledgerDirection() == movement.direction();
    }
}