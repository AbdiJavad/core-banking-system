package com.corebanking.customer.service;

import com.corebanking.customer.entity.Customer;
import com.corebanking.customer.exception.CustomerNotFoundException;
import com.corebanking.customer.exception.DuplicateCustomerException;
import com.corebanking.customer.repository.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

@Service
@Transactional
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    public Customer createCustomer(
            String customerNumber,
            String firstName,
            String lastName,
            String email,
            String phoneNumber,
            LocalDate dateOfBirth) {

        if (customerRepository.existsByCustomerNumber(customerNumber)) {
            throw new DuplicateCustomerException(
                    "Customer number already exists");
        }

        if (email != null && !email.isBlank()
                && customerRepository.existsByEmail(email)) {
            throw new DuplicateCustomerException(
                    "Email already exists");
        }

        Customer customer = new Customer(
                customerNumber,
                firstName,
                lastName
        );

        customer.setEmail(email);
        customer.setPhoneNumber(phoneNumber);
        customer.setDateOfBirth(dateOfBirth);

        return customerRepository.save(customer);
    }

    @Transactional(readOnly = true)
    public Customer getCustomerById(UUID id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new CustomerNotFoundException(
                        "Customer not found: " + id));
    }

    @Transactional(readOnly = true)
    public Customer getCustomerByNumber(String customerNumber) {
        return customerRepository.findByCustomerNumber(customerNumber)
                .orElseThrow(() -> new CustomerNotFoundException(
                        "Customer not found: " + customerNumber));
    }
}
