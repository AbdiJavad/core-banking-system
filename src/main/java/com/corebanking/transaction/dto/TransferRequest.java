package com.corebanking.transaction.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record TransferRequest(

        @NotBlank(message = "Source account number is required")
        @Size(max = 34, message = "Source account number must not exceed 34 characters")
        String sourceAccountNumber,

        @NotBlank(message = "Destination account number is required")
        @Size(max = 34, message = "Destination account number must not exceed 34 characters")
        String destinationAccountNumber,

        @NotNull(message = "Transfer amount is required")
        @DecimalMin(value = "0.0000", inclusive = false, message = "Transfer amount must be greater than zero")
        @Digits(integer = 15, fraction = 4, message = "Transfer amount supports up to 15 integer digits and 4 decimal places")
        BigDecimal amount,

        @Size(max = 500, message = "Description must not exceed 500 characters")
        String description
) {
}
