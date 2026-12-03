package com.corebanking.customer.controller;

import com.corebanking.customer.entity.Customer;
import com.corebanking.customer.exception.CustomerExceptionHandler;
import com.corebanking.customer.exception.CustomerNotFoundException;
import com.corebanking.customer.exception.DuplicateCustomerException;
import com.corebanking.customer.service.CustomerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

@ExtendWith(MockitoExtension.class)
class CustomerControllerTest {

    @Mock
    private CustomerService customerService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = standaloneSetup(
                new CustomerController(customerService)
        ).setControllerAdvice(new CustomerExceptionHandler()).build();
    }

    @Test
    void shouldCreateCustomer() throws Exception {
        Customer customer = new Customer(
                "CUST-001", "Ali", "Ahmadi"
        );

        when(customerService.createCustomer(
                "CUST-001", "Ali", "Ahmadi",
                "ali@example.com", "09120000000", null
        )).thenReturn(customer);

        mockMvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerNumber": "CUST-001",
                                  "firstName": "Ali",
                                  "lastName": "Ahmadi",
                                  "email": "ali@example.com",
                                  "phoneNumber": "09120000000",
                                  "dateOfBirth": null
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerNumber").value("CUST-001"))
                .andExpect(jsonPath("$.firstName").value("Ali"));

        verify(customerService).createCustomer(
                "CUST-001", "Ali", "Ahmadi",
                "ali@example.com", "09120000000", null
        );
    }

    @Test
    void shouldGetCustomerById() throws Exception {
        UUID customerId = UUID.randomUUID();
        Customer customer = new Customer(
                "CUST-001", "Ali", "Ahmadi"
        );

        when(customerService.getCustomerById(customerId))
                .thenReturn(customer);

        mockMvc.perform(get("/api/v1/customers/{id}", customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerNumber").value("CUST-001"))
                .andExpect(jsonPath("$.firstName").value("Ali"));

        verify(customerService).getCustomerById(customerId);
    }

    @Test
    void shouldGetCustomerByNumber() throws Exception {
        Customer customer = new Customer(
                "CUST-001", "Ali", "Ahmadi"
        );

        when(customerService.getCustomerByNumber("CUST-001"))
                .thenReturn(customer);

        mockMvc.perform(get("/api/v1/customers/number/CUST-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerNumber").value("CUST-001"))
                .andExpect(jsonPath("$.lastName").value("Ahmadi"));

        verify(customerService).getCustomerByNumber("CUST-001");
    }

    @Test
    void shouldRejectCustomerWithBlankFirstName() throws Exception {
        mockMvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerNumber": "CUST-002",
                                  "firstName": "",
                                  "lastName": "Ahmadi",
                                  "email": "ali@example.com"
                                }
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(customerService);
    }

    @Test
    void shouldReturn404WhenCustomerIsNotFound() throws Exception {
        UUID customerId = UUID.randomUUID();

        when(customerService.getCustomerById(customerId))
                .thenThrow(new CustomerNotFoundException(
                        "Customer not found: " + customerId
                ));

        mockMvc.perform(get("/api/v1/customers/{id}", customerId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message")
                        .value("Customer not found: " + customerId));
    }

    @Test
    void shouldReturn409WhenCustomerNumberAlreadyExists() throws Exception {
        when(customerService.createCustomer(
                "CUST-001", "Ali", "Ahmadi",
                "ali@example.com", "09120000000", null
        )).thenThrow(new DuplicateCustomerException(
                "Customer number already exists"
        ));

        mockMvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerNumber": "CUST-001",
                                  "firstName": "Ali",
                                  "lastName": "Ahmadi",
                                  "email": "ali@example.com",
                                  "phoneNumber": "09120000000"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("Customer number already exists"));
    }
}
