package com.att.tdp.issueflow.exception;

// Thrown when a requested resource (user, ticket, project, etc.) does not exist.
// The global exception handler maps this to 404 Not Found.
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
