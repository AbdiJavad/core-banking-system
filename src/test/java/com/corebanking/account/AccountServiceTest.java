package com.corebanking.account;

import com.corebanking.account.entity.*;
import com.corebanking.account.exception.*;
import com.corebanking.account.repository.AccountRepository;
import com.corebanking.account.service.AccountService;
import com.corebanking.auth.service.CurrentUserService;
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

    @Mock
    private CurrentUserService currentUserService;

    private AccountService accountService;

    @BeforeEach
    void setUp() {
        accountService = new AccountService(
                accountRepository,
                customerRepository,
                currentUserService
        );
    }

    @Test
    void shouldCreateAccountSuccessfully() {
        when(currentUserService.isCurrentUserAdmin()).thenReturn(true);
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
        when(currentUserService.isCurrentUserAdmin()).thenReturn(true);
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
        when(currentUserService.isCurrentUserAdmin()).thenReturn(true);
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
        when(currentUserService.isCurrentUserAdmin()).thenReturn(true);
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
        when(currentUserService.isCurrentUserAdmin()).thenReturn(true);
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
    void shouldRejectAccountCreationForAnotherCustomer() {
        UUID requestedCustomerId = UUID.randomUUID();
        UUID currentCustomerId = UUID.randomUUID();

        when(currentUserService.isCurrentUserAdmin()).thenReturn(false);
        when(currentUserService.getCurrentCustomerId())
                .thenReturn(currentCustomerId);

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> accountService.createAccount(
                        "ACC-005",
                        requestedCustomerId,
                        AccountType.CURRENT,
                        "EUR"
                ));

        verify(customerRepository, never()).findById(any(UUID.class));
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void shouldAllowAccountCreationForCurrentCustomer() {
        UUID customerId = UUID.randomUUID();
        Customer customer = mock(Customer.class);

        when(currentUserService.isCurrentUserAdmin()).thenReturn(false);
        when(currentUserService.getCurrentCustomerId()).thenReturn(customerId);
        when(customerRepository.findById(customerId))
                .thenReturn(Optional.of(customer));
        when(customer.getStatus()).thenReturn(CustomerStatus.ACTIVE);
        when(accountRepository.existsByAccountNumber("ACC-006"))
                .thenReturn(false);
        when(accountRepository.save(any(Account.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Account result = accountService.createAccount(
                "ACC-006",
                customerId,
                AccountType.SAVINGS,
                "EUR"
        );

        assertNotNull(result);
        assertEquals("ACC-006", result.getAccountNumber());
        verify(accountRepository).save(any(Account.class));
    }

    @Test
    void shouldAllowCustomerToViewOwnAccount() {
        UUID customerId = UUID.randomUUID();
        Customer customer = mock(Customer.class);
        Account account = mock(Account.class);

        when(currentUserService.isCurrentUserAdmin()).thenReturn(false);
        when(currentUserService.getCurrentCustomerId()).thenReturn(customerId);
        when(accountRepository.findByAccountNumber("ACC-007"))
                .thenReturn(Optional.of(account));
        when(account.getCustomer()).thenReturn(customer);
        when(customer.getId()).thenReturn(customerId);

        Account result = accountService.getAccountByNumber("ACC-007");

        assertSame(account, result);
    }

    @Test
    void shouldHideAnotherCustomersAccount() {
        UUID currentCustomerId = UUID.randomUUID();
        UUID accountOwnerId = UUID.randomUUID();
        Customer owner = mock(Customer.class);
        Account account = mock(Account.class);

        when(currentUserService.isCurrentUserAdmin()).thenReturn(false);
        when(currentUserService.getCurrentCustomerId())
                .thenReturn(currentCustomerId);
        when(accountRepository.findByAccountNumber("ACC-008"))
                .thenReturn(Optional.of(account));
        when(account.getCustomer()).thenReturn(owner);
        when(owner.getId()).thenReturn(accountOwnerId);

        assertThrows(AccountNotFoundException.class,
                () -> accountService.getAccountByNumber("ACC-008"));
    }

    @Test
    void shouldAllowCustomerToViewOwnAccountList() {
        UUID customerId = UUID.randomUUID();

        when(currentUserService.isCurrentUserAdmin()).thenReturn(false);
        when(currentUserService.getCurrentCustomerId()).thenReturn(customerId);
        when(customerRepository.existsById(customerId)).thenReturn(true);
        when(accountRepository.findAllByCustomer_Id(customerId))
                .thenReturn(java.util.Collections.emptyList());

        var result = accountService.getAccountsByCustomerId(customerId);

        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(accountRepository).findAllByCustomer_Id(customerId);
    }

    @Test
    void shouldHideAnotherCustomersAccountList() {
        UUID requestedCustomerId = UUID.randomUUID();
        UUID currentCustomerId = UUID.randomUUID();

        when(currentUserService.isCurrentUserAdmin()).thenReturn(false);
        when(currentUserService.getCurrentCustomerId())
                .thenReturn(currentCustomerId);

        assertThrows(AccountNotFoundException.class,
                () -> accountService.getAccountsByCustomerId(requestedCustomerId));

        verify(customerRepository, never()).existsById(any(UUID.class));
        verify(accountRepository, never()).findAllByCustomer_Id(any(UUID.class));
    }

    @Test
    void shouldAllowAdminToViewAnyCustomersAccount() {
        Customer customer = mock(Customer.class);
        Account account = mock(Account.class);

        when(currentUserService.isCurrentUserAdmin()).thenReturn(true);
        when(accountRepository.findByAccountNumber("ACC-010"))
                .thenReturn(Optional.of(account));

        Account result = accountService.getAccountByNumber("ACC-010");

        assertSame(account, result);
        verify(accountRepository).findByAccountNumber("ACC-010");
    }

    @Test
    void shouldAllowAdminToViewAnyCustomersAccountList() {
        UUID customerId = UUID.randomUUID();

        when(currentUserService.isCurrentUserAdmin()).thenReturn(true);
        when(customerRepository.existsById(customerId)).thenReturn(true);
        when(accountRepository.findAllByCustomer_Id(customerId))
                .thenReturn(java.util.Collections.emptyList());

        var result = accountService.getAccountsByCustomerId(customerId);

        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(customerRepository).existsById(customerId);
        verify(accountRepository).findAllByCustomer_Id(customerId);
    }

    @Test
    void shouldThrowExceptionWhenAccountIsNotFound() {
        when(accountRepository.findByAccountNumber("ACC-999"))
                .thenReturn(Optional.empty());

        assertThrows(AccountNotFoundException.class,
                () -> accountService.getAccountByNumber("ACC-999"));
    }
}
