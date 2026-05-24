package com.att.tdp.issueflow.exception;

// Thrown when an operation is structurally valid but violates a business rule —
// e.g. trying to add a duplicate dependency, restoring an active ticket, etc.
// The global exception handler maps this to 400 Bad Request.
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
