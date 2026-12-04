package com.corebanking.account.dto;

import com.corebanking.account.entity.AccountType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateAccountRequest(

        @NotBlank
        @Size(max = 34)
        String accountNumber,

        @NotNull
        UUID customerId,

        @NotNull
        AccountType accountType,

        @NotBlank
        @Pattern(regexp = "^[A-Za-z]{3}$",
                message = "Currency code must contain exactly 3 letters")
        String currencyCode
) {
}
