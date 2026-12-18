package com.corebanking.auth.service;

import com.corebanking.auth.dto.AuthResponse;
import com.corebanking.auth.dto.RegisterRequest;
import com.corebanking.auth.exception.UsernameAlreadyExistsException;
import com.corebanking.auth.exception.CustomerRegistrationNotAllowedException;
import com.corebanking.auth.entity.Role;
import com.corebanking.auth.entity.User;
import com.corebanking.auth.repository.UserRepository;
import com.corebanking.customer.entity.Customer;
import com.corebanking.customer.exception.CustomerNotFoundException;
import com.corebanking.customer.entity.CustomerStatus;
import com.corebanking.customer.repository.CustomerRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            CustomerRepository customerRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {

        String username = request.username().trim();

        if (userRepository.existsByUsername(username)) {
            throw new UsernameAlreadyExistsException(
                    "Username is already taken."
            );
        }

        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new CustomerNotFoundException(
                        "Customer not found."
                ));

        if (customer.getStatus() != CustomerStatus.ACTIVE) {
            throw new CustomerRegistrationNotAllowedException(
                    "Only active customers can register."
            );
        }

        if (userRepository.existsByCustomer_Id(customer.getId())) {
            throw new CustomerRegistrationNotAllowedException(
                    "This customer already has a user account."
            );
        }

        User user = new User(
                username,
                passwordEncoder.encode(request.password()),
                Role.CUSTOMER,
                customer
        );

        User savedUser = userRepository.save(user);

        return createAuthResponse(savedUser);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(String username, String password) {

        User user = userRepository.findByUsername(username.trim())
                .orElseThrow(() -> new BadCredentialsException(
                        "Invalid username or password."
                ));

        if (!user.isEnabled()) {
            throw new BadCredentialsException(
                    "Invalid username or password."
            );
        }

        Customer customer = user.getCustomer();

        if (user.getRole() == Role.CUSTOMER) {

            if (customer == null ||
                    customer.getStatus() != CustomerStatus.ACTIVE) {
                throw new BadCredentialsException(
                        "Invalid username or password."
                );
            }
        }

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new BadCredentialsException(
                    "Invalid username or password."
            );
        }

        return createAuthResponse(user);
    }

    private AuthResponse createAuthResponse(User user) {

        String token = jwtService.generateToken(user);

        return new AuthResponse(
                token,
                "Bearer",
                user.getUsername(),
                user.getRole().name()
        );
    }
}
