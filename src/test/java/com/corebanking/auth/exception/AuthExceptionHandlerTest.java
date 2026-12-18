package com.corebanking.auth.exception;

import com.corebanking.auth.controller.AuthController;
import com.corebanking.auth.dto.RegisterRequest;
import com.corebanking.auth.service.AuthService;
import com.corebanking.customer.exception.CustomerNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthExceptionHandlerTest {

    private MockMvc mockMvc;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = mock(AuthService.class);

        AuthController authController = new AuthController(authService);

        mockMvc = MockMvcBuilders
                .standaloneSetup(authController)
                .setControllerAdvice(new AuthExceptionHandler())
                .build();
    }

    @Test
    void shouldReturn409WhenUsernameAlreadyExists() throws Exception {

        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new UsernameAlreadyExistsException(
                        "Username is already taken."
                ));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "testuser",
                                    "password": "StrongPassword123",
                                    "customerId": "%s"
                                }
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("Username is already taken."));
    }

    @Test
    void shouldReturn409WhenCustomerRegistrationIsNotAllowed() throws Exception {

        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new CustomerRegistrationNotAllowedException(
                        "Only active customers can register."
                ));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "testuser",
                                    "password": "StrongPassword123",
                                    "customerId": "%s"
                                }
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("Only active customers can register."));
    }

    @Test
    void shouldReturn404WhenCustomerDoesNotExist() throws Exception {

        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new CustomerNotFoundException("Customer not found."));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "testuser",
                                    "password": "StrongPassword123",
                                    "customerId": "%s"
                                }
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message")
                        .value("Customer not found."));
    }

    @Test
    void shouldReturn401WhenCredentialsAreInvalid() throws Exception {

        when(authService.login("testuser", "WrongPassword123"))
                .thenThrow(new BadCredentialsException(
                        "Invalid username or password."
                ));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "testuser",
                                    "password": "WrongPassword123"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message")
                        .value("Invalid username or password."));
    }
}
