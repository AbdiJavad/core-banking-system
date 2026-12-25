package com.corebanking.account.service;

import com.corebanking.auth.service.CurrentUserService;
import com.corebanking.account.entity.Account;
import com.corebanking.account.entity.AccountType;
import com.corebanking.account.exception.AccountNotFoundException;
import com.corebanking.account.exception.AccountOperationNotAllowedException;
import com.corebanking.account.exception.DuplicateAccountException;
import com.corebanking.account.repository.AccountRepository;
import com.corebanking.customer.entity.Customer;
import com.corebanking.customer.entity.CustomerStatus;
import com.corebanking.customer.exception.CustomerNotFoundException;
import com.corebanking.customer.repository.CustomerRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional
public class AccountService {

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final CurrentUserService currentUserService;

    public AccountService(
            AccountRepository accountRepository,
            CustomerRepository customerRepository,
            CurrentUserService currentUserService) {
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
        this.currentUserService = currentUserService;
    }

    public Account createAccount(
            String accountNumber,
            UUID customerId,
            AccountType accountType,
            String currencyCode) {

        if (!currentUserService.isCurrentUserAdmin()
                && !customerId.equals(currentUserService.getCurrentCustomerId())) {
            throw new AccessDeniedException(
                    "You are not allowed to create an account for another customer."
            );
        }

        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException(
                        "Customer not found: " + customerId));

        if (customer.getStatus() != CustomerStatus.ACTIVE) {
            throw new AccountOperationNotAllowedException(
                    "Only active customers can open accounts");
        }

        if (accountRepository.existsByAccountNumber(accountNumber)) {
            throw new DuplicateAccountException(
                    "Account number already exists");
        }

        String normalizedCurrencyCode =
                validateCurrencyCode(currencyCode);

        Account account = new Account(
                accountNumber,
                customer,
                accountType,
                normalizedCurrencyCode
        );

        return accountRepository.save(account);
    }

    @Transactional(readOnly = true)
    public Account getAccountByNumber(String accountNumber) {
        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(
                        "Account not found"));

        if (!currentUserService.isCurrentUserAdmin()
                && !account.getCustomer().getId()
                .equals(currentUserService.getCurrentCustomerId())) {
            throw new AccountNotFoundException("Account not found");
        }

        return account;
    }

    @Transactional(readOnly = true)
    public List<Account> getAccountsByCustomerId(UUID customerId) {
        if (!currentUserService.isCurrentUserAdmin()
                && !customerId.equals(currentUserService.getCurrentCustomerId())) {
            throw new AccountNotFoundException("Account not found");
        }

        if (!customerRepository.existsById(customerId)) {
            throw new CustomerNotFoundException(
                    "Customer not found: " + customerId);
        }

        return accountRepository.findAllByCustomer_Id(customerId);
    }

    private String validateCurrencyCode(String currencyCode) {
        if (currencyCode == null || currencyCode.isBlank()) {
            throw new AccountOperationNotAllowedException(
                    "Currency code is required");
        }

        String normalizedCode =
                currencyCode.trim().toUpperCase(Locale.ROOT);

        try {
            Currency.getInstance(normalizedCode);
            return normalizedCode;
        } catch (IllegalArgumentException exception) {
            throw new AccountOperationNotAllowedException(
                    "Invalid ISO 4217 currency code: " + currencyCode);
        }
    }
}
