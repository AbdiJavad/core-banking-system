package com.corebanking.account;

import com.corebanking.account.controller.AccountController;
import com.corebanking.account.dto.AccountResponse;
import com.corebanking.account.entity.*;
import com.corebanking.account.exception.*;
import com.corebanking.account.service.AccountService;
import com.corebanking.customer.entity.Customer;
import com.corebanking.customer.exception.CustomerNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

@ExtendWith(MockitoExtension.class)
class AccountControllerTest {

    @Mock
    private AccountService accountService;

    private MockMvc mockMvc;

    private final UUID customerId = UUID.randomUUID();

    private Account createTestAccount() {
        Customer customer = new Customer(
                "CUST-001", "Ali", "Ahmadi"
        );

        return new Account(
                "ACC-001",
                customer,
                AccountType.CURRENT,
                "EUR"
        );
    }

    @BeforeEach
    void setUp() {
        mockMvc = standaloneSetup(new AccountController(accountService))
                .setControllerAdvice(new AccountExceptionHandler())
                .build();
    }

    @Test
    void shouldCreateAccountAndReturn201() throws Exception {
        Account account = createTestAccount();

        when(accountService.createAccount(
                "ACC-001",
                customerId,
                AccountType.CURRENT,
                "EUR"
        )).thenReturn(account);

        mockMvc.perform(post("/api/v1/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "accountNumber": "ACC-001",
                                  "customerId": "%s",
                                  "accountType": "CURRENT",
                                  "currencyCode": "EUR"
                                }
                                """.formatted(customerId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountNumber").value("ACC-001"))
                .andExpect(jsonPath("$.customerNumber").value("CUST-001"))
                .andExpect(jsonPath("$.accountType").value("CURRENT"))
                .andExpect(jsonPath("$.currencyCode").value("EUR"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void shouldReturnAccountByNumber() throws Exception {
        when(accountService.getAccountByNumber("ACC-001"))
                .thenReturn(createTestAccount());

        mockMvc.perform(get("/api/v1/accounts/ACC-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value("ACC-001"))
                .andExpect(jsonPath("$.currencyCode").value("EUR"));
    }

    @Test
    void shouldReturnAccountsForCustomer() throws Exception {
        when(accountService.getAccountsByCustomerId(customerId))
                .thenReturn(List.of(createTestAccount()));

        mockMvc.perform(get("/api/v1/accounts/customer/{customerId}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].accountNumber").value("ACC-001"))
                .andExpect(jsonPath("$[0].customerNumber").value("CUST-001"));
    }

    @Test
    void shouldReturn404WhenAccountDoesNotExist() throws Exception {
        when(accountService.getAccountByNumber("ACC-999"))
                .thenThrow(new AccountNotFoundException("Account not found"));

        mockMvc.perform(get("/api/v1/accounts/ACC-999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void shouldReturn404WhenCustomerDoesNotExist() throws Exception {
        when(accountService.getAccountsByCustomerId(customerId))
                .thenThrow(new CustomerNotFoundException("Customer not found"));

        mockMvc.perform(get("/api/v1/accounts/customer/{customerId}", customerId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void shouldReturn409ForDuplicateAccount() throws Exception {
        when(accountService.createAccount(
                "ACC-001",
                customerId,
                AccountType.CURRENT,
                "EUR"
        )).thenThrow(new DuplicateAccountException("Duplicate account"));

        mockMvc.perform(post("/api/v1/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "accountNumber": "ACC-001",
                                  "customerId": "%s",
                                  "accountType": "CURRENT",
                                  "currencyCode": "EUR"
                                }
                                """.formatted(customerId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void shouldReturn422WhenAccountOperationIsNotAllowed() throws Exception {
        when(accountService.createAccount(
                "ACC-001",
                customerId,
                AccountType.CURRENT,
                "EUR"
        )).thenThrow(new AccountOperationNotAllowedException("Operation not allowed"));

        mockMvc.perform(post("/api/v1/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "accountNumber": "ACC-001",
                                  "customerId": "%s",
                                  "accountType": "CURRENT",
                                  "currencyCode": "EUR"
                                }
                                """.formatted(customerId)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void shouldReturn403WhenCustomerTriesToCreateAccountForAnotherCustomer()
            throws Exception {

        when(accountService.createAccount(
                "ACC-001",
                customerId,
                AccountType.CURRENT,
                "EUR"
        )).thenThrow(new org.springframework.security.access.AccessDeniedException(
                "Not allowed"
        ));

        mockMvc.perform(post("/api/v1/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "accountNumber": "ACC-001",
                                  "customerId": "%s",
                                  "accountType": "CURRENT",
                                  "currencyCode": "EUR"
                                }
                                """.formatted(customerId)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message")
                        .value("You are not allowed to access this resource."));
    }

}
