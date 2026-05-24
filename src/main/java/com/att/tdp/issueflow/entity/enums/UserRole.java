package com.att.tdp.issueflow.entity.enums;
/**
 * Controls user permissions in the system.
 * DEVELOPER = regular user, can be assigned tickets.
 * ADMIN = elevated privileges, can restore soft-deleted items.
 */
public enum UserRole {
    DEVELOPER,
    ADMIN
}
