package com.corebanking.transaction.dto;

import com.corebanking.transaction.entity.BankTransaction;
import com.corebanking.transaction.entity.TransactionStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransferResponse(
        UUID transactionId,
        String sourceAccountNumber,
        String destinationAccountNumber,
        BigDecimal amount,
        String currencyCode,
        TransactionStatus status,
        Instant createdAt
) {

    public static TransferResponse from(BankTransaction transaction) {
        return new TransferResponse(
                transaction.getId(),
                transaction.getSourceAccount().getAccountNumber(),
                transaction.getDestinationAccount().getAccountNumber(),
                transaction.getAmount(),
                transaction.getCurrencyCode(),
                transaction.getStatus(),
                transaction.getCreatedAt()
        );
    }
}
