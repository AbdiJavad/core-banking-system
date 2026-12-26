package com.corebanking.transaction.dto;

import org.springframework.data.domain.Page;

import java.util.List;

public record TransactionHistoryPageResponse(
        List<TransactionHistoryResponse> transactions,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    public static TransactionHistoryPageResponse from(
            Page<TransactionHistoryResponse> transactionPage
    ) {
        return new TransactionHistoryPageResponse(
                transactionPage.getContent(),
                transactionPage.getNumber(),
                transactionPage.getSize(),
                transactionPage.getTotalElements(),
                transactionPage.getTotalPages()
        );
    }
}
