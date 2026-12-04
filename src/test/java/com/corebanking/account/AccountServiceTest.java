package com.corebanking.account;

import com.corebanking.account.entity.*;
import com.corebanking.account.exception.*;
import com.corebanking.account.repository.AccountRepository;
import com.corebanking.account.service.AccountService;
import com.corebanking.customer.entity.Customer;
import com.corebanking.customer.entity.CustomerStatus;
import com.corebanking.customer.exception.CustomerNotFoundException;
import com.corebanking.customer.repository.CustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private CustomerRepository customerRepository;

    private AccountService accountService;

    @BeforeEach
    void setUp() {
        accountService = new AccountService(
                accountRepository,
                customerRepository
        );
    }

    @Test
    void shouldCreateAccountSuccessfully() {
        UUID customerId = UUID.randomUUID();
        Customer customer = new Customer("CUST-001", "Ali", "Ahmadi");

        when(customerRepository.findById(customerId))
                .thenReturn(Optional.of(customer));
        when(accountRepository.existsByAccountNumber("ACC-001"))
                .thenReturn(false);
        when(accountRepository.save(any(Account.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Account result = accountService.createAccount(
                "ACC-001", customerId, AccountType.CURRENT, "eur"
        );

        assertNotNull(result);
        assertEquals("ACC-001", result.getAccountNumber());
        assertEquals("EUR", result.getCurrencyCode());
        assertEquals(AccountType.CURRENT, result.getAccountType());
        assertEquals(AccountStatus.ACTIVE, result.getStatus());
        verify(accountRepository).save(any(Account.class));
    }

    @Test
    void shouldRejectAccountCreationForBlockedCustomer() {
        UUID customerId = UUID.randomUUID();
        Customer customer = new Customer("CUST-002", "Sara", "Ahmadi");
        customer.setStatus(CustomerStatus.BLOCKED);

        when(customerRepository.findById(customerId))
                .thenReturn(Optional.of(customer));

        assertThrows(AccountOperationNotAllowedException.class,
                () -> accountService.createAccount(
                        "ACC-002", customerId, AccountType.SAVINGS, "EUR"
                ));

        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void shouldRejectAccountCreationWhenCustomerDoesNotExist() {
        UUID customerId = UUID.randomUUID();
        when(customerRepository.findById(customerId))
                .thenReturn(Optional.empty());

        assertThrows(CustomerNotFoundException.class,
                () -> accountService.createAccount(
                        "ACC-003", customerId, AccountType.CURRENT, "EUR"
                ));

        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void shouldRejectDuplicateAccountNumber() {
        UUID customerId = UUID.randomUUID();
        Customer customer = new Customer("CUST-001", "Ali", "Ahmadi");

        when(customerRepository.findById(customerId))
                .thenReturn(Optional.of(customer));
        when(accountRepository.existsByAccountNumber("ACC-001"))
                .thenReturn(true);

        assertThrows(DuplicateAccountException.class,
                () -> accountService.createAccount(
                        "ACC-001", customerId, AccountType.CURRENT, "EUR"
                ));

        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void shouldRejectInvalidCurrencyCode() {
        UUID customerId = UUID.randomUUID();
        Customer customer = new Customer("CUST-001", "Ali", "Ahmadi");

        when(customerRepository.findById(customerId))
                .thenReturn(Optional.of(customer));
        when(accountRepository.existsByAccountNumber("ACC-004"))
                .thenReturn(false);

        assertThrows(AccountOperationNotAllowedException.class,
                () -> accountService.createAccount(
                        "ACC-004", customerId, AccountType.CURRENT, "ZZZ"
                ));

        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void shouldThrowExceptionWhenAccountIsNotFound() {
        when(accountRepository.findByAccountNumber("ACC-999"))
                .thenReturn(Optional.empty());

        assertThrows(AccountNotFoundException.class,
                () -> accountService.getAccountByNumber("ACC-999"));
    }
}
