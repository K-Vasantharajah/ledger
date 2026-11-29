package com.kobi.ledger.domain;

import java.time.LocalDate;

public record LedgerMovement(
        long journalEntryId,
        LocalDate effectiveDate,
        Direction direction,
        long amountPence,
        String idempotencyKey,
        String description) {
}