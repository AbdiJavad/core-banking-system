package com.corebanking.customer;

import com.corebanking.customer.entity.Customer;
import com.corebanking.customer.exception.CustomerNotFoundException;
import com.corebanking.customer.exception.DuplicateCustomerException;
import com.corebanking.customer.repository.CustomerRepository;
import com.corebanking.customer.service.CustomerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    private CustomerService customerService;

    @BeforeEach
    void setUp() {
        customerService = new CustomerService(customerRepository);
    }

    @Test
    void shouldCreateCustomerSuccessfully() {
        Customer customer = new Customer("CUST-001", "Ali", "Ahmadi");

        when(customerRepository.existsByCustomerNumber("CUST-001"))
                .thenReturn(false);
        when(customerRepository.save(any(Customer.class)))
                .thenReturn(customer);

        Customer result = customerService.createCustomer(
                "CUST-001", "Ali", "Ahmadi",
                "ali@example.com", "09120000000", null
        );

        assertNotNull(result);
        assertEquals("CUST-001", result.getCustomerNumber());
        assertEquals("Ali", result.getFirstName());
        verify(customerRepository).save(any(Customer.class));
    }

    @Test
    void shouldRejectDuplicateCustomerNumber() {
        when(customerRepository.existsByCustomerNumber("CUST-001"))
                .thenReturn(true);

        assertThrows(DuplicateCustomerException.class, () ->
                customerService.createCustomer(
                        "CUST-001", "Ali", "Ahmadi",
                        null, null, null
                )
        );

        verify(customerRepository, never()).save(any(Customer.class));
    }

    @Test
    void shouldRejectDuplicateEmail() {
        when(customerRepository.existsByCustomerNumber("CUST-002"))
                .thenReturn(false);
        when(customerRepository.existsByEmail("ali@example.com"))
                .thenReturn(true);

        assertThrows(DuplicateCustomerException.class, () ->
                customerService.createCustomer(
                        "CUST-002", "Ali", "Ahmadi",
                        "ali@example.com", null, null
                )
        );

        verify(customerRepository, never()).save(any(Customer.class));
    }

    @Test
    void shouldGetCustomerByIdSuccessfully() {
        Customer customer = new Customer("CUST-001", "Ali", "Ahmadi");
        UUID customerId = UUID.randomUUID();

        when(customerRepository.findById(customerId))
                .thenReturn(Optional.of(customer));

        Customer result = customerService.getCustomerById(customerId);

        assertNotNull(result);
        assertEquals("Ali", result.getFirstName());
        verify(customerRepository).findById(customerId);
    }

    @Test
    void shouldThrowExceptionWhenCustomerIsNotFound() {
        UUID customerId = UUID.randomUUID();

        when(customerRepository.findById(customerId))
                .thenReturn(Optional.empty());

        assertThrows(CustomerNotFoundException.class, () ->
                customerService.getCustomerById(customerId)
        );
    }
}
