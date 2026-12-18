package com.corebanking.auth.service;

import com.corebanking.auth.entity.User;
import com.corebanking.auth.repository.UserRepository;
import com.corebanking.customer.entity.Customer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CurrentUserServiceTest {

    private UserRepository userRepository;
    private CurrentUserService currentUserService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        currentUserService = new CurrentUserService(userRepository);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(String username) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        username,
                        "N/A",
                        List.of()
                )
        );
    }

    @Test
    void shouldReturnCurrentCustomerId() {
        UUID customerId = UUID.randomUUID();

        Customer customer = mock(Customer.class);
        when(customer.getId()).thenReturn(customerId);

        User user = mock(User.class);
        when(user.getCustomer()).thenReturn(customer);
        when(user.getRole()).thenReturn(com.corebanking.auth.entity.Role.CUSTOMER);

        authenticate("testuser");
        when(userRepository.findByUsername("testuser"))
                .thenReturn(Optional.of(user));

        UUID result = currentUserService.getCurrentCustomerId();

        assertThat(result).isEqualTo(customerId);
    }

    @Test
    void shouldRejectRequestWhenUserIsNotAuthenticated() {
        SecurityContextHolder.clearContext();

        assertThatThrownBy(() -> currentUserService.getCurrentCustomerId())
                .isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }

    @Test
    void shouldRejectUserWithoutCustomer() {
        User user = mock(User.class);

        authenticate("admin");
        when(userRepository.findByUsername("admin"))
                .thenReturn(Optional.of(user));
        when(user.getCustomer()).thenReturn(null);

        assertThatThrownBy(() -> currentUserService.getCurrentCustomerId())
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void shouldRejectWhenUserDoesNotExist() {
        authenticate("unknown");
        when(userRepository.findByUsername("unknown"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> currentUserService.getCurrentCustomerId())
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void shouldIdentifyAdminUser() {
        User user = mock(User.class);
        when(user.getRole()).thenReturn(com.corebanking.auth.entity.Role.ADMIN);
        authenticate("admin");
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(user));
        assertThat(currentUserService.isCurrentUserAdmin()).isTrue();
    }

    @Test
    void shouldRejectAdminWhenRequestingCustomerId() {
        User user = mock(User.class);
        when(user.getRole()).thenReturn(com.corebanking.auth.entity.Role.ADMIN);
        authenticate("admin");
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(user));
        assertThatThrownBy(() -> currentUserService.getCurrentCustomerId()).isInstanceOf(AccessDeniedException.class);
    }

}
