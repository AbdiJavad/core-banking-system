package com.corebanking.auth.service;

import com.corebanking.auth.dto.AuthResponse;
import com.corebanking.auth.dto.RegisterRequest;
import com.corebanking.auth.entity.Role;
import com.corebanking.auth.entity.User;
import com.corebanking.auth.repository.UserRepository;
import com.corebanking.customer.entity.Customer;
import com.corebanking.customer.entity.CustomerStatus;
import com.corebanking.customer.repository.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    @Test
    void shouldRegisterCustomerSuccessfully() {

        UUID customerId = UUID.randomUUID();

        RegisterRequest request = new RegisterRequest(
                "testuser",
                "StrongPassword123",
                customerId
        );

        Customer customer = mock(Customer.class);

        when(userRepository.existsByUsername("testuser"))
                .thenReturn(false);

        when(customerRepository.findById(customerId))
                .thenReturn(Optional.of(customer));

        when(customer.getStatus())
                .thenReturn(CustomerStatus.ACTIVE);

        when(customer.getId())
                .thenReturn(customerId);

        when(userRepository.existsByCustomer_Id(customerId))
                .thenReturn(false);

        when(passwordEncoder.encode("StrongPassword123"))
                .thenReturn("hashed-password");

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(jwtService.generateToken(any(User.class)))
                .thenReturn("test-jwt-token");

        AuthResponse response = authService.register(request);

        assertThat(response.username()).isEqualTo("testuser");
        assertThat(response.role()).isEqualTo("CUSTOMER");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.accessToken()).isEqualTo("test-jwt-token");

        verify(userRepository).save(argThat(user ->
                user.getUsername().equals("testuser")
                        && user.getPassword().equals("hashed-password")
                        && user.getRole() == Role.CUSTOMER
                        && user.getCustomer() == customer
        ));
    }

    @Test
    void shouldRejectRegistrationWhenUsernameAlreadyExists() {

        UUID customerId = UUID.randomUUID();

        RegisterRequest request = new RegisterRequest(
                "testuser",
                "StrongPassword123",
                customerId
        );

        when(userRepository.existsByUsername("testuser"))
                .thenReturn(true);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> authService.register(request)
        )
                .isInstanceOf(com.corebanking.auth.exception.UsernameAlreadyExistsException.class)
                .hasMessage("Username is already taken.");

        verify(customerRepository, never()).findById(any());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldRejectRegistrationWhenCustomerIsInactive() {

        UUID customerId = UUID.randomUUID();

        RegisterRequest request = new RegisterRequest(
                "testuser",
                "StrongPassword123",
                customerId
        );

        Customer customer = mock(Customer.class);

        when(userRepository.existsByUsername("testuser"))
                .thenReturn(false);

        when(customerRepository.findById(customerId))
                .thenReturn(Optional.of(customer));

        when(customer.getStatus())
                .thenReturn(CustomerStatus.INACTIVE);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> authService.register(request)
        )
                .isInstanceOf(com.corebanking.auth.exception.CustomerRegistrationNotAllowedException.class)
                .hasMessage("Only active customers can register.");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void shouldRejectRegistrationWhenCustomerAlreadyHasUserAccount() {

        UUID customerId = UUID.randomUUID();

        RegisterRequest request = new RegisterRequest(
                "newuser",
                "StrongPassword123",
                customerId
        );

        Customer customer = mock(Customer.class);

        when(userRepository.existsByUsername("newuser"))
                .thenReturn(false);

        when(customerRepository.findById(customerId))
                .thenReturn(Optional.of(customer));

        when(customer.getStatus())
                .thenReturn(CustomerStatus.ACTIVE);

        when(customer.getId())
                .thenReturn(customerId);

        when(userRepository.existsByCustomer_Id(customerId))
                .thenReturn(true);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> authService.register(request)
        )
                .isInstanceOf(com.corebanking.auth.exception.CustomerRegistrationNotAllowedException.class)
                .hasMessage("This customer already has a user account.");

        verify(userRepository, never()).save(any(User.class));
    }


    @Test
    void shouldLoginSuccessfully() {

        Customer customer = mock(Customer.class);
        when(customer.getStatus()).thenReturn(CustomerStatus.ACTIVE);

        User user = new User(
                "testuser",
                "hashed-password",
                Role.CUSTOMER,
                customer
        );

        when(userRepository.findByUsername("testuser"))
                .thenReturn(Optional.of(user));


        when(passwordEncoder.matches("StrongPassword123", "hashed-password"))
                .thenReturn(true);

        when(jwtService.generateToken(user))
                .thenReturn("test-jwt-token");

        AuthResponse response = authService.login(
                "testuser",
                "StrongPassword123"
        );

        assertThat(response.username()).isEqualTo("testuser");
        assertThat(response.role()).isEqualTo("CUSTOMER");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.accessToken()).isEqualTo("test-jwt-token");

        verify(passwordEncoder).matches("StrongPassword123", "hashed-password");
        verify(jwtService).generateToken(user);
    }


    @Test
    void shouldRejectLoginWhenCustomerHasNoLinkedCustomer() {

        User user = new User(
                "orphanuser",
                "hashed-password",
                Role.CUSTOMER,
                null
        );

        when(userRepository.findByUsername("orphanuser"))
                .thenReturn(Optional.of(user));

        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> authService.login("orphanuser", "StrongPassword123")
        )
                .isInstanceOf(org.springframework.security.authentication.BadCredentialsException.class)
                .hasMessage("Invalid username or password.");

        verify(jwtService, never()).generateToken(any(User.class));
    }

    @Test
    void shouldRejectLoginWhenPasswordIsIncorrect() {

        Customer customer = mock(Customer.class);
        when(customer.getStatus()).thenReturn(CustomerStatus.ACTIVE);

        User user = new User(
                "testuser",
                "hashed-password",
                Role.CUSTOMER,
                customer
        );

        when(userRepository.findByUsername("testuser"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches("WrongPassword123", "hashed-password"))
                .thenReturn(false);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> authService.login("testuser", "WrongPassword123")
        )
                .isInstanceOf(org.springframework.security.authentication.BadCredentialsException.class)
                .hasMessage("Invalid username or password.");

        verify(passwordEncoder).matches("WrongPassword123", "hashed-password");
        verify(jwtService, never()).generateToken(any(User.class));
    }


    @Test
    void shouldRejectLoginWhenUsernameDoesNotExist() {

        when(userRepository.findByUsername("unknownuser"))
                .thenReturn(Optional.empty());

        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> authService.login("unknownuser", "StrongPassword123")
        )
                .isInstanceOf(org.springframework.security.authentication.BadCredentialsException.class)
                .hasMessage("Invalid username or password.");

        verify(userRepository).findByUsername("unknownuser");
        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(jwtService, never()).generateToken(any(User.class));
    }


    @Test
    void shouldRejectLoginWhenUserIsDisabled() {

        User user = new User(
                "disableduser",
                "hashed-password",
                Role.CUSTOMER,
                null
        );
        user.setEnabled(false);

        when(userRepository.findByUsername("disableduser"))
                .thenReturn(Optional.of(user));

        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> authService.login("disableduser", "StrongPassword123")
        )
                .isInstanceOf(org.springframework.security.authentication.BadCredentialsException.class)
                .hasMessage("Invalid username or password.");

        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(jwtService, never()).generateToken(any(User.class));
    }

    @Test
    void shouldRejectLoginWhenCustomerIsInactive() {
        Customer customer = mock(Customer.class);
        when(customer.getStatus()).thenReturn(CustomerStatus.INACTIVE);
        User user = new User("inactivecustomer", "hashed-password", Role.CUSTOMER, customer);
        when(userRepository.findByUsername("inactivecustomer")).thenReturn(Optional.of(user));

        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> authService.login("inactivecustomer", "StrongPassword123")
        )
                .isInstanceOf(org.springframework.security.authentication.BadCredentialsException.class)
                .hasMessage("Invalid username or password.");

        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(jwtService, never()).generateToken(any(User.class));
    }

    @Test
    void shouldRejectLoginWhenCustomerIsBlocked() {
        Customer customer = mock(Customer.class);
        when(customer.getStatus()).thenReturn(CustomerStatus.BLOCKED);
        User user = new User("blockedcustomer", "hashed-password", Role.CUSTOMER, customer);
        when(userRepository.findByUsername("blockedcustomer")).thenReturn(Optional.of(user));

        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> authService.login("blockedcustomer", "StrongPassword123")
        )
                .isInstanceOf(org.springframework.security.authentication.BadCredentialsException.class)
                .hasMessage("Invalid username or password.");

        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(jwtService, never()).generateToken(any(User.class));
    }

}
