package com.library.util;

/**
 * Custom domain exception for business rule violations, validation errors,
 * and database persistence failures in the Library Management System.
 */
public class LibraryException extends RuntimeException {

    public LibraryException(String message) {
        super(message);
    }

    public LibraryException(String message, Throwable cause) {
        super(message, cause);
    }
}
