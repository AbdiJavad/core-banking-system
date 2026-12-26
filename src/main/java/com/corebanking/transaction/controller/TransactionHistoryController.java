package com.corebanking.transaction.controller;

import com.corebanking.transaction.dto.TransactionHistoryPageResponse;
import com.corebanking.transaction.entity.TransactionStatus;
import com.corebanking.transaction.service.TransactionHistoryService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionHistoryController {

    private final TransactionHistoryService transactionHistoryService;

    public TransactionHistoryController(
            TransactionHistoryService transactionHistoryService
    ) {
        this.transactionHistoryService = transactionHistoryService;
    }

    @GetMapping("/accounts/{accountNumber}")
    public ResponseEntity<TransactionHistoryPageResponse> getAccountTransactionHistory(
            @PathVariable String accountNumber,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            Instant startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            Instant endDate,
            @RequestParam(required = false) TransactionStatus status
    ) {
        TransactionHistoryPageResponse response =
                transactionHistoryService.getAccountTransactionHistory(
                        accountNumber,
                        page,
                        size,
                        startDate,
                        endDate,
                        status
                );

        return ResponseEntity.ok(response);
    }
}
