package com.att.tdp.issueflow.dto.request;

import com.att.tdp.issueflow.entity.enums.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateUserRequest {

    @NotBlank
    private String username;

    @NotBlank
    @Email
    private String email;

    @NotBlank
    private String fullName;

    // Password is accepted on creation, hashed by the service with BCrypt, and never returned.
    @NotBlank
    private String password;

    @NotNull
    private UserRole role;
}
