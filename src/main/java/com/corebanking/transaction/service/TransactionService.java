package com.corebanking.transaction.service;

import com.corebanking.auth.service.CurrentUserService;
import com.corebanking.account.entity.Account;
import com.corebanking.account.entity.AccountStatus;
import com.corebanking.account.exception.AccountNotFoundException;
import com.corebanking.account.repository.AccountRepository;
import com.corebanking.ledger.entity.LedgerEntry;
import com.corebanking.ledger.entity.LedgerEntryType;
import com.corebanking.ledger.repository.LedgerEntryRepository;
import com.corebanking.ledger.service.LedgerService;
import com.corebanking.transaction.dto.TransferRequest;
import com.corebanking.transaction.dto.TransferResponse;
import com.corebanking.transaction.entity.BankTransaction;
import com.corebanking.transaction.entity.TransactionStatus;
import com.corebanking.transaction.exception.IdempotencyKeyConflictException;
import com.corebanking.transaction.exception.InsufficientFundsException;
import com.corebanking.transaction.exception.InvalidTransferException;
import com.corebanking.transaction.repository.BankTransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Objects;

@Service
public class TransactionService {

    private final AccountRepository accountRepository;
    private final BankTransactionRepository bankTransactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final LedgerService ledgerService;
    private final CurrentUserService currentUserService;

    public TransactionService(
            AccountRepository accountRepository,
            BankTransactionRepository bankTransactionRepository,
            LedgerEntryRepository ledgerEntryRepository,
            LedgerService ledgerService,
            CurrentUserService currentUserService) {
        this.accountRepository = accountRepository;
        this.bankTransactionRepository = bankTransactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.ledgerService = ledgerService;
        this.currentUserService = currentUserService;
    }

    @Transactional
    public TransferResponse transfer(
            TransferRequest request,
            String idempotencyKey) {

        validateIdempotencyKey(idempotencyKey);

        String sourceNumber = request.sourceAccountNumber().trim();
        String destinationNumber = request.destinationAccountNumber().trim();
        String normalizedKey = idempotencyKey.trim();

        if (sourceNumber.equals(destinationNumber)) {
            throw new InvalidTransferException(
                    "Source and destination accounts must be different");
        }

        if (request.amount() == null || request.amount().signum() <= 0) {
            throw new InvalidTransferException(
                    "Transfer amount must be greater than zero");
        }

        var existingTransaction = bankTransactionRepository
                .findByIdempotencyKey(normalizedKey);

        if (existingTransaction.isPresent()) {
            BankTransaction existing = existingTransaction.get();

            validateSourceAccountOwnership(existing.getSourceAccount());

            if (!matchesRequest(
                    existing,
                    sourceNumber,
                    destinationNumber,
                    request.amount(),
                    request.description())) {
                throw new IdempotencyKeyConflictException(
                        "Idempotency key has already been used with different transfer details");
            }

            return TransferResponse.from(existing);
        }

        // Lock accounts in a deterministic order to reduce deadlocks.
        String firstAccountNumber =
                sourceNumber.compareTo(destinationNumber) < 0
                        ? sourceNumber
                        : destinationNumber;

        String secondAccountNumber =
                sourceNumber.compareTo(destinationNumber) < 0
                        ? destinationNumber
                        : sourceNumber;

        Account firstAccount = lockAccount(firstAccountNumber);
        Account secondAccount = lockAccount(secondAccountNumber);

        Account sourceAccount =
                firstAccount.getAccountNumber().equals(sourceNumber)
                        ? firstAccount
                        : secondAccount;

        Account destinationAccount =
                firstAccount.getAccountNumber().equals(destinationNumber)
                        ? firstAccount
                        : secondAccount;

        // Re-check idempotency after acquiring account locks.
        var transactionAfterLock =
                bankTransactionRepository.findByIdempotencyKey(normalizedKey);

        if (transactionAfterLock.isPresent()) {
            BankTransaction existing = transactionAfterLock.get();

            validateSourceAccountOwnership(existing.getSourceAccount());

            if (!matchesRequest(
                    existing,
                    sourceNumber,
                    destinationNumber,
                    request.amount(),
                    request.description())) {
                throw new IdempotencyKeyConflictException(
                        "Idempotency key has already been used with different transfer details");
            }

            return TransferResponse.from(existing);
        }

        validateSourceAccountOwnership(sourceAccount);
        validateAccounts(sourceAccount, destinationAccount);
        validateCurrencyAndAmount(sourceAccount, destinationAccount, request.amount());

        BigDecimal availableBalance =
                ledgerService.calculateBalance(sourceAccount.getId());

        if (availableBalance.compareTo(request.amount()) < 0) {
            throw new InsufficientFundsException(
                    "Insufficient funds in source account");
        }

        BankTransaction transaction = new BankTransaction(
                normalizedKey,
                sourceAccount,
                destinationAccount,
                request.amount(),
                sourceAccount.getCurrencyCode(),
                request.description()
        );

        transaction = bankTransactionRepository.saveAndFlush(transaction);

        LedgerEntry debitEntry = new LedgerEntry(
                transaction,
                sourceAccount,
                LedgerEntryType.DEBIT,
                request.amount(),
                sourceAccount.getCurrencyCode()
        );

        LedgerEntry creditEntry = new LedgerEntry(
                transaction,
                destinationAccount,
                LedgerEntryType.CREDIT,
                request.amount(),
                destinationAccount.getCurrencyCode()
        );

        ledgerEntryRepository.saveAll(
                java.util.List.of(debitEntry, creditEntry)
        );

        transaction.setStatus(TransactionStatus.COMPLETED);

        transaction = bankTransactionRepository.save(transaction);

        return TransferResponse.from(transaction);
    }

    private Account lockAccount(String accountNumber) {
        return accountRepository.findByAccountNumberForUpdate(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(
                        "Account not found: " + accountNumber));
    }

    private void validateAccounts(
            Account sourceAccount,
            Account destinationAccount) {

        if (sourceAccount.getStatus() != AccountStatus.ACTIVE) {
            throw new InvalidTransferException(
                    "Source account is not active");
        }

        if (destinationAccount.getStatus() != AccountStatus.ACTIVE) {
            throw new InvalidTransferException(
                    "Destination account is not active");
        }
    }

    private void validateCurrencyAndAmount(
            Account sourceAccount,
            Account destinationAccount,
            BigDecimal amount) {

        String sourceCurrency = sourceAccount.getCurrencyCode();
        String destinationCurrency = destinationAccount.getCurrencyCode();

        if (!sourceCurrency.equals(destinationCurrency)) {
            throw new InvalidTransferException(
                    "Source and destination accounts must have the same currency");
        }

        try {
            int fractionDigits =
                    Currency.getInstance(sourceCurrency).getDefaultFractionDigits();

            if (fractionDigits < 0
                    || amount.stripTrailingZeros().scale() > fractionDigits) {
                throw new InvalidTransferException(
                        "Amount has too many decimal places for " + sourceCurrency);
            }
        } catch (IllegalArgumentException exception) {
            throw new InvalidTransferException(
                    "Invalid account currency: " + sourceCurrency);
        }
    }

    private boolean matchesRequest(
            BankTransaction existing,
            String sourceNumber,
            String destinationNumber,
            BigDecimal amount,
            String description) {

        return existing.getSourceAccount().getAccountNumber().equals(sourceNumber)
                && existing.getDestinationAccount().getAccountNumber().equals(destinationNumber)
                && existing.getAmount().compareTo(amount) == 0
                && Objects.equals(existing.getDescription(), description);
    }

    private void validateSourceAccountOwnership(Account sourceAccount) {
        if (currentUserService.isCurrentUserAdmin()) {
            return;
        }

        if (!sourceAccount.getCustomer().getId()
                .equals(currentUserService.getCurrentCustomerId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "You are not allowed to transfer money from this account."
            );
        }
    }

    private void validateIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null
                || idempotencyKey.isBlank()
                || idempotencyKey.trim().length() > 100) {
            throw new InvalidTransferException(
                    "A valid Idempotency-Key header is required (maximum 100 characters)");
        }
    }
}
