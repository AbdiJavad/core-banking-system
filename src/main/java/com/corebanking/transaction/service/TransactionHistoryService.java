package com.corebanking.transaction.service;

import com.corebanking.account.entity.Account;
import com.corebanking.account.service.AccountService;
import com.corebanking.transaction.dto.TransactionHistoryPageResponse;
import com.corebanking.transaction.dto.TransactionHistoryResponse;
import com.corebanking.transaction.entity.TransactionStatus;
import com.corebanking.transaction.repository.BankTransactionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Service
public class TransactionHistoryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AccountService accountService;
    private final BankTransactionRepository transactionRepository;

    public TransactionHistoryService(
            AccountService accountService,
            BankTransactionRepository transactionRepository
    ) {
        this.accountService = accountService;
        this.transactionRepository = transactionRepository;
    }

    @Transactional(readOnly = true)
    public TransactionHistoryPageResponse getAccountTransactionHistory(
            String accountNumber,
            int page,
            int size,
            Instant startDate,
            Instant endDate,
            TransactionStatus status
    ) {
        validateRequest(page, size, startDate, endDate);

        Account account = accountService.getAccountByNumber(accountNumber);

        PageRequest pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );

        Page<TransactionHistoryResponse> transactionPage =
                transactionRepository.findAccountTransactionHistory(
                        account.getId(),
                        startDate,
                        endDate,
                        status,
                        pageable
                ).map(transaction ->
                        TransactionHistoryResponse.from(
                                transaction,
                                account.getId()
                        )
                );

        return TransactionHistoryPageResponse.from(transactionPage);
    }

    private void validateRequest(
            int page,
            int size,
            Instant startDate,
            Instant endDate
    ) {
        if (page < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page number cannot be negative."
            );
        }

        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page size must be between 1 and 100."
            );
        }

        if (startDate != null && endDate != null
                && startDate.isAfter(endDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Start date must not be after end date."
            );
        }
    }
}
