package com.corebanking.auth.service;

import com.corebanking.auth.entity.Role;
import com.corebanking.auth.entity.User;
import com.corebanking.auth.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class CurrentUserService {

    private final UserRepository userRepository;

    public CurrentUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public boolean isCurrentUserAdmin() {
        return getCurrentUser().getRole() == Role.ADMIN;
    }

    @Transactional(readOnly = true)
    public UUID getCurrentCustomerId() {
        User user = getCurrentUser();

        if (user.getRole() != Role.CUSTOMER || user.getCustomer() == null) {
            throw new AccessDeniedException(
                    "Current user is not associated with a customer."
            );
        }

        return user.getCustomer().getId();
    }

    private User getCurrentUser() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null
                || authentication.getName().equals("anonymousUser")) {

            throw new AuthenticationCredentialsNotFoundException(
                    "Authenticated user not found."
            );
        }

        return userRepository.findByUsername(authentication.getName())
                .orElseThrow(() ->
                        new UsernameNotFoundException("User not found.")
                );
    }
}
