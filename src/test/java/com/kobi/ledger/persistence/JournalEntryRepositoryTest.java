package com.kobi.ledger.persistence;

import com.kobi.ledger.TestcontainersConfiguration;
import com.kobi.ledger.domain.Account;
import com.kobi.ledger.domain.AccountType;
import com.kobi.ledger.domain.Direction;
import com.kobi.ledger.domain.JournalEntry;
import com.kobi.ledger.domain.LedgerMovement;
import com.kobi.ledger.domain.Posting;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class JournalEntryRepositoryTest {

    @Autowired
    JournalEntryRepository repository;
    @Autowired
    AccountRepository accounts;
    @Autowired
    JdbcClient jdbc;

    @Test
    void rollsBackWholeEntryWhenAPostingFails() {
        long bank = accounts.create(new Account("asset:bank:rollback-test", AccountType.ASSET, "GBP"));
        long missingAccount = 999_999L;

        var entry = new JournalEntry("rollback-test", LocalDate.of(2026, 10, 24), "Should not survive",
                List.of(new Posting(bank, Direction.DEBIT, 10_000), // succeeds
                        new Posting(missingAccount, Direction.CREDIT, 10_000))); // fails

        assertThrows(DataIntegrityViolationException.class, () -> repository.save(entry));

        long count = jdbc.sql("SELECT COUNT(*) FROM journal_entries WHERE idempotency_key = :key")
                .param("key", "rollback-test")
                .query(Long.class)
                .single();
        assertEquals(0, count); // the entry row must be gone too
    }

    @Test
    void savesEntryWithAllPostings() {
        long david = accounts.create(new Account("customer:david:gbp", AccountType.LIABILITY, "GBP"));
        long charlotte = accounts.create(new Account("customer:charlotte:gbp", AccountType.LIABILITY, "GBP"));

        var entry = new JournalEntry("save-entry-test", LocalDate.of(2026, 10, 25), "Should survive",
                List.of(new Posting(david, Direction.DEBIT, 10_000),
                        new Posting(charlotte, Direction.CREDIT, 10_000)));

        long entryId = repository.save(entry);

        long count = jdbc.sql("SELECT COUNT(*) FROM postings WHERE journal_entry_id = :id")
                .param("id", entryId)
                .query(Long.class)
                .single();
        assertEquals(2, count);
    }

    @Test
    void readsBackSavedEntry() {
        long erin = accounts.create(new Account("customer:erin:gbp", AccountType.LIABILITY, "GBP"));
        long frank = accounts.create(new Account("customer:frank:gbp", AccountType.LIABILITY, "GBP"));

        var entry = new JournalEntry("reads-back-saved-entry-test", LocalDate.of(2026, 10, 25), "Erin pays Frank",
                List.of(new Posting(erin, Direction.DEBIT, 10_000),
                        new Posting(frank, Direction.CREDIT, 10_000)));

        long id = repository.save(entry);
        var found = repository.findById(id);

        assertTrue(found.isPresent());
        assertEquals(entry, found.get());
    }

    @Test
    void returnsEmptyForUnknownEntryId() {
        var found = repository.findById(999_999L);

        assertTrue(found.isEmpty());
    }

    @Test
    void findsIdByIdempotencyKey() {
        long grace = accounts.create(new Account("customer:grace:gbp", AccountType.LIABILITY, "GBP"));
        long henry = accounts.create(new Account("customer:henry:gbp", AccountType.LIABILITY, "GBP"));

        var entry = new JournalEntry("find-by-key-test", LocalDate.of(2026, 10, 25), "Grace pays Henry",
                List.of(new Posting(grace, Direction.DEBIT, 10_000),
                        new Posting(henry, Direction.CREDIT, 10_000)));

        long savedId = repository.save(entry);
        var foundId = repository.findIdByIdempotencyKey("find-by-key-test");

        assertEquals(savedId, foundId.orElseThrow());
    }

    @Test
    void returnsEmptyForUnknownIdempotencyKey() {
        var foundId = repository.findIdByIdempotencyKey("unknown-key");
        assertTrue(foundId.isEmpty());
    }

    @Test
    void listsMovementsForAccountInDateRange() {
        long bank = accounts.create(new Account("movements-range:bank", AccountType.ASSET, "GBP"));
        long customer = accounts.create(new Account("movements-range:customer", AccountType.LIABILITY, "GBP"));

        for (var day : List.of(1, 15, 30)) {
            repository.save(new JournalEntry("movements-range-" + day, LocalDate.of(2026, 11, day), "Top-up " + day,
                    List.of(new Posting(bank, Direction.DEBIT, 10_000),
                            new Posting(customer, Direction.CREDIT, 10_000))));
        }

        var movements = repository.movementsFor(bank, LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 30));

        assertEquals(2, movements.size());
        var first = movements.get(0);
        assertEquals(new LedgerMovement(first.journalEntryId(), LocalDate.of(2026, 11, 15), Direction.DEBIT,
                10_000, "movements-range-15", "Top-up 15"), first);
        assertEquals(LocalDate.of(2026, 11, 30), movements.get(1).effectiveDate());
    }
}