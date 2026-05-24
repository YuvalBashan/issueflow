package com.att.tdp.issueflow.entity;

import com.att.tdp.issueflow.entity.enums.UserRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * Represents a system user — the identity behind ticket assignments and comments.
 *
 * Extends BaseEntity to inherit the auto-generated Long id.
 * username and email are unique constraints enforced both at DB level (unique=true)
 * and at service level (checked before save).
 *
 * password is stored as a BCrypt hash — never plain text.
 * It is excluded from API responses (see UserResponse DTO).
 */
@Entity
@Table(name = "users")
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User extends BaseEntity {

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String fullName;

    // Stored as a BCrypt hash — never as plain text
    @Column(nullable = false)
    private String password;

    // Stored as "DEVELOPER" / "ADMIN" string — safe to reorder enum constants later
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserRole role;
}