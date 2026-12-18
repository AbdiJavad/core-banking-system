package com.corebanking.auth.exception;

public class CustomerRegistrationNotAllowedException extends RuntimeException {

    public CustomerRegistrationNotAllowedException(String message) {
        super(message);
    }
}
