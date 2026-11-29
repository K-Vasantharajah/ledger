package com.kobi.ledger.persistence;

import com.kobi.ledger.domain.Direction;
import com.kobi.ledger.domain.JournalEntry;
import com.kobi.ledger.domain.LedgerMovement;
import com.kobi.ledger.domain.Posting;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JournalEntryRepository {

    private final JdbcClient jdbc;

    public JournalEntryRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<JournalEntry> findById(long id) {
        List<Posting> postings = jdbc.sql("""
                SELECT account_id, direction, amount_pence
                FROM postings
                WHERE journal_entry_id = :id
                ORDER BY id
                """)
                .param("id", id)
                .query((rs, rowNum) -> new Posting(
                        rs.getLong("account_id"),
                        Direction.valueOf(rs.getString("direction")),
                        rs.getLong("amount_pence")))
                .list();

        return jdbc.sql("""
                SELECT idempotency_key, effective_date, description
                FROM journal_entries
                WHERE id = :id
                """)
                .param("id", id)
                .query((rs, rowNum) -> new JournalEntry(
                        rs.getString("idempotency_key"),
                        rs.getObject("effective_date", LocalDate.class),
                        rs.getString("description"),
                        postings))
                .optional();
    }

    public Optional<Long> findIdByIdempotencyKey(String key) {
        return jdbc.sql("""
                SELECT id
                FROM journal_entries
                WHERE idempotency_key = :key
                """)
                .param("key", key)
                .query(Long.class)
                .optional();
    }

    @Transactional
    public long save(JournalEntry entry) {
        return insert(entry, null);
    }

    @Transactional
    public long saveReversal(JournalEntry reversal, long originalId) {
        return insert(reversal, originalId);
    }

    private long insert(JournalEntry entry, Long reversalOfId) {
        var keyHolder = new GeneratedKeyHolder();
        jdbc.sql("""
                INSERT INTO journal_entries (idempotency_key, effective_date, description, reversal_of_id)
                VALUES (:key, :date, :description, :reversalOfId)
                """)
                .param("key", entry.idempotencyKey())
                .param("date", entry.effectiveDate())
                .param("description", entry.description())
                .param("reversalOfId", reversalOfId)
                .update(keyHolder, "id");
        long entryId = keyHolder.getKey().longValue();

        for (Posting posting : entry.postings()) {
            jdbc.sql("""
                    INSERT INTO postings (journal_entry_id, account_id, direction, amount_pence)
                    VALUES (:entryId, :accountId, :direction, :amount)
                    """)
                    .param("entryId", entryId)
                    .param("accountId", posting.accountId())
                    .param("direction", posting.direction().name())
                    .param("amount", posting.amountPence())
                    .update();
        }
        return entryId;
    }

    public boolean isReversed(long entryId) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM journal_entries WHERE reversal_of_id = :id)")
                .param("id", entryId)
                .query(Boolean.class)
                .single();
    }

    public List<LedgerMovement> movementsFor(long accountId, LocalDate from, LocalDate to) {
        return jdbc.sql("""
                SELECT e.id AS journal_entry_id, e.effective_date, p.direction, p.amount_pence, e.idempotency_key, e.description
                FROM postings p
                JOIN journal_entries e ON e.id = p.journal_entry_id
                WHERE p.account_id = :accountId
                AND e.effective_date BETWEEN :from AND :to
                ORDER BY e.effective_date, p.id
                """)
                .param("accountId", accountId)
                .param("from", from)
                .param("to", to)
                .query((rs, rowNum) -> new LedgerMovement(
                        rs.getLong("journal_entry_id"),
                        rs.getObject("effective_date", LocalDate.class),
                        Direction.valueOf(rs.getString("direction")),
                        rs.getLong("amount_pence"),
                        rs.getString("idempotency_key"),
                        rs.getString("description")))
                .list();
    }
}