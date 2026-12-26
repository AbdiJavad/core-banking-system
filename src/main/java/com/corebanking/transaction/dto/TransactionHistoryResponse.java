package com.corebanking.transaction.dto;

import com.corebanking.transaction.entity.BankTransaction;
import com.corebanking.transaction.entity.TransactionStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionHistoryResponse(
        UUID transactionId,
        String sourceAccountNumber,
        String destinationAccountNumber,
        BigDecimal amount,
        String currencyCode,
        TransactionStatus status,
        String description,
        Instant createdAt,
        String direction
) {

    public static TransactionHistoryResponse from(
            BankTransaction transaction,
            UUID accountId
    ) {
        String direction = transaction.getSourceAccount()
                .getId()
                .equals(accountId) ? "DEBIT" : "CREDIT";

        return new TransactionHistoryResponse(
                transaction.getId(),
                transaction.getSourceAccount().getAccountNumber(),
                transaction.getDestinationAccount().getAccountNumber(),
                transaction.getAmount(),
                transaction.getCurrencyCode(),
                transaction.getStatus(),
                transaction.getDescription(),
                transaction.getCreatedAt(),
                direction
        );
    }
}
