package com.kibo.dropservice.exception;

public class DropNotFoundException extends RuntimeException {
    public DropNotFoundException(String message) {
        super(message);
    }
}
