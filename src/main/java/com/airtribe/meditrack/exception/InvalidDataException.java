package com.airtribe.meditrack.exception;

/** Thrown when input data breaks a business or format rule. Unchecked, so setters stay simple. */
public class InvalidDataException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidDataException(String message) {
        super(message);
    }

    /** Chains the original cause, for example an IOException or a parse error. */
    public InvalidDataException(String message, Throwable cause) {
        super(message, cause);
    }
}
