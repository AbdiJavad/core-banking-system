package com.corebanking.transaction.repository;

import com.corebanking.transaction.entity.BankTransaction;
import com.corebanking.transaction.entity.TransactionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface BankTransactionRepository
        extends JpaRepository<BankTransaction, UUID> {

    Optional<BankTransaction> findByIdempotencyKey(String idempotencyKey);

    boolean existsByIdempotencyKey(String idempotencyKey);

    @EntityGraph(attributePaths = {"sourceAccount", "destinationAccount"})
    @Query(
            value = """
                    SELECT t
                    FROM BankTransaction t
                    WHERE (
                        t.sourceAccount.id = :accountId
                        OR t.destinationAccount.id = :accountId
                    )
                    AND t.createdAt >= COALESCE(:startDate, t.createdAt)
                    AND t.createdAt <= COALESCE(:endDate, t.createdAt)
                    AND t.status = COALESCE(:status, t.status)
                    """,
            countQuery = """
                    SELECT COUNT(t)
                    FROM BankTransaction t
                    WHERE (
                        t.sourceAccount.id = :accountId
                        OR t.destinationAccount.id = :accountId
                    )
                    AND t.createdAt >= COALESCE(:startDate, t.createdAt)
                    AND t.createdAt <= COALESCE(:endDate, t.createdAt)
                    AND t.status = COALESCE(:status, t.status)
                    """
    )
    Page<BankTransaction> findAccountTransactionHistory(
            @Param("accountId") UUID accountId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate,
            @Param("status") TransactionStatus status,
            Pageable pageable
    );
}
