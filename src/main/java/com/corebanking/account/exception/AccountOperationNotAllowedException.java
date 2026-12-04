package com.corebanking.account.exception;

public class AccountOperationNotAllowedException extends RuntimeException {

    public AccountOperationNotAllowedException(String message) {
        super(message);
    }
}
