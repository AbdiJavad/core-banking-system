package com.corebanking.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record RegisterRequest(

        @NotBlank(message = "Username is required.")
        @Size(min = 3, max = 100, message = "Username must be between 3 and 100 characters.")
        String username,

        @NotBlank(message = "Password is required.")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters.")
        String password,

        @NotNull(message = "Customer ID is required.")
        UUID customerId

) {
}
