package com.corebanking.customer.controller;

import com.corebanking.customer.dto.CreateCustomerRequest;
import com.corebanking.customer.dto.CustomerResponse;
import com.corebanking.customer.entity.Customer;
import com.corebanking.customer.service.CustomerService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping
    public ResponseEntity<CustomerResponse> createCustomer(
            @Valid @RequestBody CreateCustomerRequest request) {

        Customer customer = customerService.createCustomer(
                request.customerNumber(),
                request.firstName(),
                request.lastName(),
                request.email(),
                request.phoneNumber(),
                request.dateOfBirth()
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(CustomerResponse.from(customer));
    }

    @GetMapping("/{id}")
    public ResponseEntity<CustomerResponse> getCustomerById(
            @PathVariable UUID id) {

        Customer customer = customerService.getCustomerById(id);
        return ResponseEntity.ok(CustomerResponse.from(customer));
    }

    @GetMapping("/number/{customerNumber}")
    public ResponseEntity<CustomerResponse> getCustomerByNumber(
            @PathVariable String customerNumber) {

        Customer customer =
                customerService.getCustomerByNumber(customerNumber);

        return ResponseEntity.ok(CustomerResponse.from(customer));
    }
}
