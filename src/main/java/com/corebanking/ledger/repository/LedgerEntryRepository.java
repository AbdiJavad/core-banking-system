package com.corebanking.ledger.repository;

import com.corebanking.ledger.entity.LedgerEntry;
import com.corebanking.ledger.entity.LedgerEntryType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, UUID> {

    @Query("""
            SELECT COALESCE(
                SUM(
                    CASE
                        WHEN entry.entryType = :credit THEN entry.amount
                        WHEN entry.entryType = :debit THEN -entry.amount
                        ELSE 0
                    END
                ),
                0
            )
            FROM LedgerEntry entry
            WHERE entry.account.id = :accountId
            """)
    BigDecimal calculateBalance(
            @Param("accountId") UUID accountId,
            @Param("credit") LedgerEntryType credit,
            @Param("debit") LedgerEntryType debit
    );

    List<LedgerEntry> findAllByBankTransaction_Id(UUID transactionId);
}
