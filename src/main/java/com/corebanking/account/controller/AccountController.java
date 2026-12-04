package com.corebanking.account.controller;

import com.corebanking.account.dto.AccountResponse;
import com.corebanking.account.dto.CreateAccountRequest;
import com.corebanking.account.entity.Account;
import com.corebanking.account.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(
            @Valid @RequestBody CreateAccountRequest request) {

        Account account = accountService.createAccount(
                request.accountNumber(),
                request.customerId(),
                request.accountType(),
                request.currencyCode()
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(AccountResponse.from(account));
    }

    @GetMapping("/{accountNumber}")
    public ResponseEntity<AccountResponse> getAccountByNumber(
            @PathVariable String accountNumber) {

        Account account =
                accountService.getAccountByNumber(accountNumber);

        return ResponseEntity.ok(AccountResponse.from(account));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<AccountResponse>> getAccountsByCustomerId(
            @PathVariable UUID customerId) {

        List<AccountResponse> accounts =
                accountService.getAccountsByCustomerId(customerId)
                        .stream()
                        .map(AccountResponse::from)
                        .toList();

        return ResponseEntity.ok(accounts);
    }
}
