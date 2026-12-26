package com.corebanking.transaction.service;

import com.corebanking.account.entity.Account;
import com.corebanking.account.entity.AccountType;
import com.corebanking.account.service.AccountService;
import com.corebanking.customer.entity.Customer;
import com.corebanking.transaction.dto.TransactionHistoryPageResponse;
import com.corebanking.transaction.entity.BankTransaction;
import com.corebanking.transaction.entity.TransactionStatus;
import com.corebanking.transaction.repository.BankTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionHistoryServiceTest {

    @Mock
    private AccountService accountService;

    @Mock
    private BankTransactionRepository transactionRepository;

    private TransactionHistoryService transactionHistoryService;

    private Account account;
    private Account otherAccount;

    @BeforeEach
    void setUp() {
        transactionHistoryService = new TransactionHistoryService(
                accountService,
                transactionRepository
        );

        Customer customer = new Customer(
                "CUST-001",
                "Ali",
                "Ahmadi"
        );

        Customer otherCustomer = new Customer(
                "CUST-002",
                "Sara",
                "Mohammadi"
        );

        ReflectionTestUtils.setField(
                customer, "id", UUID.randomUUID()
        );

        ReflectionTestUtils.setField(
                otherCustomer, "id", UUID.randomUUID()
        );

        account = new Account(
                "ACC-001",
                customer,
                AccountType.CURRENT,
                "EUR"
        );

        otherAccount = new Account(
                "ACC-002",
                otherCustomer,
                AccountType.CURRENT,
                "EUR"
        );

        ReflectionTestUtils.setField(
                account, "id", UUID.randomUUID()
        );

        ReflectionTestUtils.setField(
                otherAccount, "id", UUID.randomUUID()
        );
    }

    @Test
    void shouldReturnIncomingAndOutgoingTransactions() {
        when(accountService.getAccountByNumber("ACC-001"))
                .thenReturn(account);

        BankTransaction outgoing = createTransaction(
                "KEY-001",
                account,
                otherAccount,
                "100.00",
                Instant.parse("2026-01-10T10:00:00Z")
        );

        BankTransaction incoming = createTransaction(
                "KEY-002",
                otherAccount,
                account,
                "50.00",
                Instant.parse("2026-01-11T10:00:00Z")
        );

        when(transactionRepository.findAccountTransactionHistory(
                eq(account.getId()),
                isNull(),
                isNull(),
                isNull(),
                any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(outgoing, incoming)));

        TransactionHistoryPageResponse response =
                transactionHistoryService.getAccountTransactionHistory(
                        "ACC-001",
                        0,
                        20,
                        null,
                        null,
                        null
                );

        assertEquals(2, response.transactions().size());

        assertEquals(
                "DEBIT",
                response.transactions().get(0).direction()
        );

        assertEquals(
                "CREDIT",
                response.transactions().get(1).direction()
        );

        assertEquals(
                "ACC-001",
                response.transactions().get(0).sourceAccountNumber()
        );

        assertEquals(
                "ACC-001",
                response.transactions().get(1).destinationAccountNumber()
        );
    }

    @Test
    void shouldApplyPaginationAndSortByNewestFirst() {
        when(accountService.getAccountByNumber("ACC-001"))
                .thenReturn(account);

        when(transactionRepository.findAccountTransactionHistory(
                eq(account.getId()),
                isNull(),
                isNull(),
                isNull(),
                any(Pageable.class)
        )).thenReturn(new PageImpl<>(
                List.of(),
                PageRequest.of(1, 10),
                25
        ));

        TransactionHistoryPageResponse response =
                transactionHistoryService.getAccountTransactionHistory(
                        "ACC-001",
                        1,
                        10,
                        null,
                        null,
                        null
                );

        ArgumentCaptor<Pageable> pageableCaptor =
                ArgumentCaptor.forClass(Pageable.class);

        verify(transactionRepository).findAccountTransactionHistory(
                eq(account.getId()),
                isNull(),
                isNull(),
                isNull(),
                pageableCaptor.capture()
        );

        Pageable pageable = pageableCaptor.getValue();

        assertEquals(1, pageable.getPageNumber());
        assertEquals(10, pageable.getPageSize());
        assertEquals(
                Sort.Direction.DESC,
                pageable.getSort().getOrderFor("createdAt").getDirection()
        );

        assertEquals(25, response.totalElements());
        assertEquals(3, response.totalPages());
    }

    @Test
    void shouldPassDateAndStatusFiltersToRepository() {
        when(accountService.getAccountByNumber("ACC-001"))
                .thenReturn(account);

        Instant startDate = Instant.parse("2026-01-01T00:00:00Z");
        Instant endDate = Instant.parse("2026-01-31T23:59:59Z");

        when(transactionRepository.findAccountTransactionHistory(
                eq(account.getId()),
                eq(startDate),
                eq(endDate),
                eq(TransactionStatus.COMPLETED),
                any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of()));

        transactionHistoryService.getAccountTransactionHistory(
                "ACC-001",
                0,
                20,
                startDate,
                endDate,
                TransactionStatus.COMPLETED
        );

        verify(transactionRepository).findAccountTransactionHistory(
                eq(account.getId()),
                eq(startDate),
                eq(endDate),
                eq(TransactionStatus.COMPLETED),
                any(Pageable.class)
        );
    }

    @Test
    void shouldRejectNegativePageNumber() {
        assertBadRequest(() ->
                transactionHistoryService.getAccountTransactionHistory(
                        "ACC-001", -1, 20, null, null, null
                )
        );

        verifyNoInteractions(accountService, transactionRepository);
    }

    @Test
    void shouldRejectInvalidPageSize() {
        assertBadRequest(() ->
                transactionHistoryService.getAccountTransactionHistory(
                        "ACC-001", 0, 0, null, null, null
                )
        );

        assertBadRequest(() ->
                transactionHistoryService.getAccountTransactionHistory(
                        "ACC-001", 0, 101, null, null, null
                )
        );

        verifyNoInteractions(accountService, transactionRepository);
    }

    @Test
    void shouldRejectStartDateAfterEndDate() {
        Instant startDate = Instant.parse("2026-02-01T00:00:00Z");
        Instant endDate = Instant.parse("2026-01-01T00:00:00Z");

        assertBadRequest(() ->
                transactionHistoryService.getAccountTransactionHistory(
                        "ACC-001",
                        0,
                        20,
                        startDate,
                        endDate,
                        null
                )
        );

        verifyNoInteractions(accountService, transactionRepository);
    }

    private BankTransaction createTransaction(
            String idempotencyKey,
            Account sourceAccount,
            Account destinationAccount,
            String amount,
            Instant createdAt
    ) {
        BankTransaction transaction = new BankTransaction(
                idempotencyKey,
                sourceAccount,
                destinationAccount,
                new BigDecimal(amount),
                "EUR",
                "Test transaction"
        );

        ReflectionTestUtils.setField(
                transaction, "id", UUID.randomUUID()
        );

        ReflectionTestUtils.setField(
                transaction, "createdAt", createdAt
        );

        transaction.setStatus(TransactionStatus.COMPLETED);

        return transaction;
    }

    private void assertBadRequest(Runnable action) {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                action::run
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }
}
