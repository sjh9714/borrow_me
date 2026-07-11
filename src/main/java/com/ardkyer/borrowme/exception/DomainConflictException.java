package com.ardkyer.borrowme.exception;

public class DomainConflictException extends IllegalStateException {
    public DomainConflictException(String message) {
        super(message);
    }
}
