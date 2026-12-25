package com.corebanking.transaction.service;

import com.corebanking.account.entity.Account;
import com.corebanking.account.entity.AccountStatus;
import com.corebanking.account.entity.AccountType;
import com.corebanking.account.repository.AccountRepository;
import com.corebanking.customer.entity.Customer;
import com.corebanking.ledger.entity.LedgerEntry;
import com.corebanking.ledger.entity.LedgerEntryType;
import com.corebanking.ledger.repository.LedgerEntryRepository;
import com.corebanking.auth.service.CurrentUserService;
import com.corebanking.ledger.service.LedgerService;
import com.corebanking.transaction.dto.TransferRequest;
import com.corebanking.transaction.dto.TransferResponse;
import com.corebanking.transaction.entity.BankTransaction;
import com.corebanking.transaction.entity.TransactionStatus;
import com.corebanking.transaction.exception.InsufficientFundsException;
import com.corebanking.transaction.exception.IdempotencyKeyConflictException;
import com.corebanking.transaction.exception.InvalidTransferException;
import com.corebanking.transaction.repository.BankTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.springframework.test.util.ReflectionTestUtils;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private BankTransactionRepository bankTransactionRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private LedgerService ledgerService;

    @Mock
    private CurrentUserService currentUserService;

    private TransactionService transactionService;

    private Account sourceAccount;
    private Account destinationAccount;
    private Customer sourceCustomer;
    private Customer destinationCustomer;

    @BeforeEach
    void setUp() {
        transactionService = new TransactionService(
                accountRepository,
                bankTransactionRepository,
                ledgerEntryRepository,
                ledgerService,
                currentUserService
        );


        sourceCustomer = new Customer("CUST-001", "Ali", "Ahmadi");
        destinationCustomer = new Customer("CUST-002", "Sara", "Mohammadi");

        ReflectionTestUtils.setField(sourceCustomer, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(destinationCustomer, "id", UUID.randomUUID());

        sourceAccount = new Account(
                "ACC-001",
                sourceCustomer,
                AccountType.CURRENT,
                "EUR"
        );

        destinationAccount = new Account(
                "ACC-002",
                destinationCustomer,
                AccountType.CURRENT,
                "EUR"
        );

    }

    @Test
    void shouldTransferMoneySuccessfully() {
        TransferRequest request = new TransferRequest(
                "ACC-001",
                "ACC-002",
                new BigDecimal("100.00"),
                "Test transfer"
        );

        when(currentUserService.isCurrentUserAdmin()).thenReturn(false);
        when(currentUserService.getCurrentCustomerId())
                .thenReturn(sourceCustomer.getId());

        when(bankTransactionRepository.findByIdempotencyKey("KEY-001"))
                .thenReturn(Optional.empty());

        when(accountRepository.findByAccountNumberForUpdate("ACC-001"))
                .thenReturn(Optional.of(sourceAccount));

        when(accountRepository.findByAccountNumberForUpdate("ACC-002"))
                .thenReturn(Optional.of(destinationAccount));

        when(ledgerService.calculateBalance(isNull()))
                .thenReturn(new BigDecimal("500.00"));

        when(bankTransactionRepository.saveAndFlush(any(BankTransaction.class)))
                .thenAnswer(invocation -> {
                    BankTransaction transaction = invocation.getArgument(0);
                    return transaction;
                });

        when(bankTransactionRepository.save(any(BankTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TransferResponse response = transactionService.transfer(
                request,
                "KEY-001"
        );

        assertNotNull(response);
        assertEquals("ACC-001", response.sourceAccountNumber());
        assertEquals("ACC-002", response.destinationAccountNumber());
        assertEquals(0, new BigDecimal("100.00").compareTo(response.amount()));
        assertEquals("EUR", response.currencyCode());
        assertEquals(TransactionStatus.COMPLETED, response.status());

        ArgumentCaptor<List<LedgerEntry>> ledgerEntriesCaptor =
                ArgumentCaptor.forClass(List.class);

        verify(ledgerEntryRepository).saveAll(ledgerEntriesCaptor.capture());

        List<LedgerEntry> entries = ledgerEntriesCaptor.getValue();

        assertEquals(2, entries.size());

        assertTrue(entries.stream().anyMatch(entry ->
                entry.getEntryType() == LedgerEntryType.DEBIT
                        && entry.getAccount() == sourceAccount
                        && entry.getAmount().compareTo(new BigDecimal("100.00")) == 0
        ));

        assertTrue(entries.stream().anyMatch(entry ->
                entry.getEntryType() == LedgerEntryType.CREDIT
                        && entry.getAccount() == destinationAccount
                        && entry.getAmount().compareTo(new BigDecimal("100.00")) == 0
        ));

        verify(bankTransactionRepository).saveAndFlush(
                any(BankTransaction.class)
        );

        verify(bankTransactionRepository).save(
                any(BankTransaction.class)
        );

        verify(accountRepository).findByAccountNumberForUpdate("ACC-001");
        verify(accountRepository).findByAccountNumberForUpdate("ACC-002");

        verify(ledgerService).calculateBalance(sourceAccount.getId());
    }

    @Test
    void shouldRejectTransferWhenBalanceIsInsufficient() {
        when(currentUserService.isCurrentUserAdmin()).thenReturn(true);
        TransferRequest request = new TransferRequest(
                "ACC-001",
                "ACC-002",
                new BigDecimal("100.00"),
                "Insufficient funds test"
        );

        when(bankTransactionRepository.findByIdempotencyKey("KEY-002"))
                .thenReturn(Optional.empty());

        when(accountRepository.findByAccountNumberForUpdate("ACC-001"))
                .thenReturn(Optional.of(sourceAccount));

        when(accountRepository.findByAccountNumberForUpdate("ACC-002"))
                .thenReturn(Optional.of(destinationAccount));

        when(ledgerService.calculateBalance(isNull()))
                .thenReturn(new BigDecimal("50.00"));

        assertThrows(
                InsufficientFundsException.class,
                () -> transactionService.transfer(request, "KEY-002")
        );

        verify(bankTransactionRepository, never())
                .saveAndFlush(any(BankTransaction.class));

        verify(ledgerEntryRepository, never()).saveAll(anyList());
    }


    @Test
    void shouldRejectTransferFromBlockedAccount() {
        when(currentUserService.isCurrentUserAdmin()).thenReturn(true);
        sourceAccount.setStatus(AccountStatus.BLOCKED);

        TransferRequest request = new TransferRequest(
                "ACC-001",
                "ACC-002",
                new BigDecimal("100.00"),
                "Blocked account test"
        );

        when(bankTransactionRepository.findByIdempotencyKey("KEY-003"))
                .thenReturn(Optional.empty());

        when(accountRepository.findByAccountNumberForUpdate("ACC-001"))
                .thenReturn(Optional.of(sourceAccount));

        when(accountRepository.findByAccountNumberForUpdate("ACC-002"))
                .thenReturn(Optional.of(destinationAccount));

        assertThrows(
                InvalidTransferException.class,
                () -> transactionService.transfer(request, "KEY-003")
        );

        verify(bankTransactionRepository, never())
                .saveAndFlush(any(BankTransaction.class));

        verify(ledgerEntryRepository, never()).saveAll(anyList());

        verify(ledgerService, never()).calculateBalance(any());
    }


    @Test
    void shouldReturnExistingTransactionForDuplicateIdempotencyKey() {
        when(currentUserService.isCurrentUserAdmin()).thenReturn(true);
        TransferRequest request = new TransferRequest(
                "ACC-001",
                "ACC-002",
                new BigDecimal("100.00"),
                "Duplicate request test"
        );

        BankTransaction existingTransaction = new BankTransaction(
                "KEY-004",
                sourceAccount,
                destinationAccount,
                new BigDecimal("100.00"),
                "EUR",
                "Duplicate request test"
        );
        existingTransaction.setStatus(TransactionStatus.COMPLETED);

        when(bankTransactionRepository.findByIdempotencyKey("KEY-004"))
                .thenReturn(Optional.of(existingTransaction));

        TransferResponse response = transactionService.transfer(
                request,
                "KEY-004"
        );

        assertNotNull(response);
        assertEquals(TransactionStatus.COMPLETED, response.status());
        assertEquals("ACC-001", response.sourceAccountNumber());
        assertEquals("ACC-002", response.destinationAccountNumber());
        assertEquals(0, new BigDecimal("100.00").compareTo(response.amount()));

        verify(accountRepository, never())
                .findByAccountNumberForUpdate(anyString());

        verify(bankTransactionRepository, never())
                .saveAndFlush(any(BankTransaction.class));

        verify(ledgerEntryRepository, never()).saveAll(anyList());
    }


    @Test
    void shouldRejectSameIdempotencyKeyWithDifferentTransferDetails() {
        when(currentUserService.isCurrentUserAdmin()).thenReturn(true);
        TransferRequest newRequest = new TransferRequest(
                "ACC-001",
                "ACC-002",
                new BigDecimal("200.00"),
                "Different transfer"
        );

        BankTransaction existingTransaction = new BankTransaction(
                "KEY-005",
                sourceAccount,
                destinationAccount,
                new BigDecimal("100.00"),
                "EUR",
                "Original transfer"
        );
        existingTransaction.setStatus(TransactionStatus.COMPLETED);

        when(bankTransactionRepository.findByIdempotencyKey("KEY-005"))
                .thenReturn(Optional.of(existingTransaction));

        assertThrows(
                IdempotencyKeyConflictException.class,
                () -> transactionService.transfer(newRequest, "KEY-005")
        );

        verify(accountRepository, never())
                .findByAccountNumberForUpdate(anyString());

        verify(bankTransactionRepository, never())
                .saveAndFlush(any(BankTransaction.class));

        verify(ledgerEntryRepository, never()).saveAll(anyList());
    }


    @Test
    void shouldRejectTransferFromAnotherCustomersAccount() {
        TransferRequest request = new TransferRequest(
                "ACC-001",
                "ACC-002",
                new BigDecimal("100.00"),
                "Unauthorized transfer test"
        );

        when(currentUserService.isCurrentUserAdmin()).thenReturn(false);
        when(currentUserService.getCurrentCustomerId())
                .thenReturn(destinationCustomer.getId());

        when(bankTransactionRepository.findByIdempotencyKey("KEY-006"))
                .thenReturn(Optional.empty());

        when(accountRepository.findByAccountNumberForUpdate("ACC-001"))
                .thenReturn(Optional.of(sourceAccount));

        when(accountRepository.findByAccountNumberForUpdate("ACC-002"))
                .thenReturn(Optional.of(destinationAccount));

        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> transactionService.transfer(request, "KEY-006")
        );

        verify(bankTransactionRepository, never())
                .saveAndFlush(any(BankTransaction.class));

        verify(bankTransactionRepository, never())
                .save(any(BankTransaction.class));

        verify(ledgerEntryRepository, never()).saveAll(anyList());

        verify(ledgerService, never()).calculateBalance(any());
    }


    @Test
    void shouldAllowCustomerToTransferFromOwnAccount() {
        TransferRequest request = new TransferRequest(
                "ACC-001",
                "ACC-002",
                new BigDecimal("100.00"),
                "Customer own account transfer"
        );

        when(currentUserService.isCurrentUserAdmin()).thenReturn(false);
        when(currentUserService.getCurrentCustomerId())
                .thenReturn(sourceCustomer.getId());

        when(bankTransactionRepository.findByIdempotencyKey("KEY-007"))
                .thenReturn(Optional.empty());

        when(accountRepository.findByAccountNumberForUpdate("ACC-001"))
                .thenReturn(Optional.of(sourceAccount));

        when(accountRepository.findByAccountNumberForUpdate("ACC-002"))
                .thenReturn(Optional.of(destinationAccount));

        when(ledgerService.calculateBalance(isNull()))
                .thenReturn(new BigDecimal("500.00"));

        when(bankTransactionRepository.saveAndFlush(any(BankTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(bankTransactionRepository.save(any(BankTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TransferResponse response = transactionService.transfer(
                request,
                "KEY-007"
        );

        assertNotNull(response);
        assertEquals(TransactionStatus.COMPLETED, response.status());
        assertEquals("ACC-001", response.sourceAccountNumber());
        assertEquals("ACC-002", response.destinationAccountNumber());

        verify(ledgerEntryRepository).saveAll(anyList());
        verify(bankTransactionRepository).saveAndFlush(any(BankTransaction.class));
        verify(bankTransactionRepository).save(any(BankTransaction.class));
    }


    @Test
    void shouldNotExposeAnotherCustomersTransactionByIdempotencyKey() {
        TransferRequest request = new TransferRequest(
                "ACC-001",
                "ACC-002",
                new BigDecimal("100.00"),
                "Duplicate request test"
        );

        BankTransaction existingTransaction = new BankTransaction(
                "KEY-008",
                sourceAccount,
                destinationAccount,
                new BigDecimal("100.00"),
                "EUR",
                "Another customer's transaction"
        );
        existingTransaction.setStatus(TransactionStatus.COMPLETED);

        when(currentUserService.isCurrentUserAdmin()).thenReturn(false);
        when(currentUserService.getCurrentCustomerId())
                .thenReturn(destinationCustomer.getId());

        when(bankTransactionRepository.findByIdempotencyKey("KEY-008"))
                .thenReturn(Optional.of(existingTransaction));

        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> transactionService.transfer(request, "KEY-008")
        );

        verify(accountRepository, never())
                .findByAccountNumberForUpdate(anyString());

        verify(bankTransactionRepository, never())
                .saveAndFlush(any(BankTransaction.class));

        verify(bankTransactionRepository, never())
                .save(any(BankTransaction.class));

        verify(ledgerEntryRepository, never()).saveAll(anyList());
    }


    @Test
    void shouldRejectDuplicateIdempotencyRequestFromAnotherCustomer() {
        BankTransaction existingTransaction = new BankTransaction(
                "KEY-007",
                sourceAccount,
                destinationAccount,
                new BigDecimal("100.00"),
                "EUR",
                "Existing transfer"
        );

        existingTransaction.setStatus(TransactionStatus.COMPLETED);

        TransferRequest request = new TransferRequest(
                "ACC-001",
                "ACC-002",
                new BigDecimal("100.00"),
                "Existing transfer"
        );

        when(currentUserService.isCurrentUserAdmin()).thenReturn(false);
        when(currentUserService.getCurrentCustomerId())
                .thenReturn(destinationCustomer.getId());
        when(bankTransactionRepository.findByIdempotencyKey("KEY-007"))
                .thenReturn(Optional.of(existingTransaction));

        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> transactionService.transfer(request, "KEY-007")
        );

        verify(accountRepository, never())
                .findByAccountNumberForUpdate(anyString());
        verify(bankTransactionRepository, never())
                .saveAndFlush(any(BankTransaction.class));
        verify(ledgerEntryRepository, never()).saveAll(anyList());
    }

}
