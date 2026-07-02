package com.kibo.dropservice.exception;

public class InvalidHoldStateException extends RuntimeException {
    public InvalidHoldStateException(String message) {
        super(message);
    }
}
