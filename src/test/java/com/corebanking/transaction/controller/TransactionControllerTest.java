package com.corebanking.transaction.controller;

import com.corebanking.transaction.dto.TransferRequest;
import com.corebanking.transaction.dto.TransferResponse;
import com.corebanking.transaction.entity.TransactionStatus;
import com.corebanking.transaction.exception.IdempotencyKeyConflictException;
import com.corebanking.transaction.exception.InsufficientFundsException;
import com.corebanking.transaction.exception.TransactionExceptionHandler;
import com.corebanking.transaction.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

@ExtendWith(MockitoExtension.class)
class TransactionControllerTest {

    @Mock
    private TransactionService transactionService;

    private MockMvc mockMvc;

    private TransferResponse createTransferResponse() {
        return new TransferResponse(
                UUID.randomUUID(),
                "ACC-001",
                "ACC-002",
                new BigDecimal("100.00"),
                "EUR",
                TransactionStatus.COMPLETED,
                Instant.parse("2026-12-04T10:00:00Z")
        );
    }

    @BeforeEach
    void setUp() {
        mockMvc = standaloneSetup(
                new TransactionController(transactionService)
        )
                .setControllerAdvice(new TransactionExceptionHandler())
                .build();
    }

    @Test
    void shouldTransferMoneyAndReturn201() throws Exception {
        TransferResponse response = createTransferResponse();

        when(transactionService.transfer(
                any(TransferRequest.class),
                eq("KEY-001")
        )).thenReturn(response);

        mockMvc.perform(post("/api/v1/transactions/transfers")
                        .header("Idempotency-Key", "KEY-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sourceAccountNumber": "ACC-001",
                                  "destinationAccountNumber": "ACC-002",
                                  "amount": 100.00,
                                  "description": "Test transfer"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sourceAccountNumber").value("ACC-001"))
                .andExpect(jsonPath("$.destinationAccountNumber").value("ACC-002"))
                .andExpect(jsonPath("$.amount").value(100.00))
                .andExpect(jsonPath("$.currencyCode").value("EUR"))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        verify(transactionService).transfer(
                any(TransferRequest.class),
                eq("KEY-001")
        );
    }

    @Test
    void shouldReturn422WhenBalanceIsInsufficient() throws Exception {
        when(transactionService.transfer(
                any(TransferRequest.class),
                eq("KEY-002")
        )).thenThrow(new InsufficientFundsException("Insufficient funds"));

        mockMvc.perform(post("/api/v1/transactions/transfers")
                        .header("Idempotency-Key", "KEY-002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sourceAccountNumber": "ACC-001",
                                  "destinationAccountNumber": "ACC-002",
                                  "amount": 100.00
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.message").value("Insufficient funds"));
    }

    @Test
    void shouldReturn409WhenIdempotencyKeyIsReusedWithDifferentDetails() throws Exception {
        when(transactionService.transfer(
                any(TransferRequest.class),
                eq("KEY-003")
        )).thenThrow(new IdempotencyKeyConflictException(
                "Idempotency key was already used for a different request"
        ));

        mockMvc.perform(post("/api/v1/transactions/transfers")
                        .header("Idempotency-Key", "KEY-003")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sourceAccountNumber": "ACC-001",
                                  "destinationAccountNumber": "ACC-002",
                                  "amount": 200.00
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void shouldReturn400WhenRequestIsInvalid() throws Exception {
        mockMvc.perform(post("/api/v1/transactions/transfers")
                        .header("Idempotency-Key", "KEY-004")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sourceAccountNumber": "",
                                  "destinationAccountNumber": "ACC-002",
                                  "amount": 0
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(transactionService);
    }

    @Test
    void shouldReturn403WhenCustomerIsNotAllowedToTransferFromAccount()
            throws Exception {

        when(transactionService.transfer(
                any(TransferRequest.class),
                eq("KEY-005")
        )).thenThrow(new org.springframework.security.access.AccessDeniedException(
                "Not allowed"
        ));

        mockMvc.perform(post("/api/v1/transactions/transfers")
                        .header("Idempotency-Key", "KEY-005")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sourceAccountNumber": "ACC-001",
                                  "destinationAccountNumber": "ACC-002",
                                  "amount": 100.00
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message")
                        .value("You are not allowed to access this resource."));
    }

}
