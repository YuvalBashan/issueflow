package com.att.tdp.issueflow.service;

import com.att.tdp.issueflow.dto.request.CreateUserRequest;
import com.att.tdp.issueflow.dto.request.UpdateUserRequest;
import com.att.tdp.issueflow.dto.response.UserResponse;
import com.att.tdp.issueflow.entity.User;
import com.att.tdp.issueflow.entity.enums.UserRole;
import com.att.tdp.issueflow.exception.BusinessRuleException;
import com.att.tdp.issueflow.exception.ResourceNotFoundException;
import com.att.tdp.issueflow.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;

    @InjectMocks private UserService userService;

    private User developer;

    @BeforeEach
    void setUp() {
        developer = User.builder()
                .username("alice")
                .email("alice@example.com")
                .fullName("Alice")
                .role(UserRole.DEVELOPER)
                .build();
        developer.setId(1L);
    }

    @Test
    void createUser_happy_encodesPasswordAndReturnsResponse() {
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secret")).thenReturn("hashed");
        when(userRepository.save(any())).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });

        // Field order: username, email, fullName, password, role
        UserResponse res = userService.createUser(
                new CreateUserRequest("alice", "alice@example.com", "Alice", "secret", UserRole.DEVELOPER));

        assertThat(res.getUsername()).isEqualTo("alice");
        assertThat(res.getId()).isEqualTo(1L);
        verify(passwordEncoder).encode("secret");
    }

    @Test
    void createUser_duplicateUsername_throws() {
        when(userRepository.existsByUsername("alice")).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(
                new CreateUserRequest("alice", "other@example.com", "Alice", "pass", UserRole.DEVELOPER)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Username already taken");
    }

    @Test
    void createUser_duplicateEmail_throws() {
        when(userRepository.existsByUsername("newuser")).thenReturn(false);
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(
                new CreateUserRequest("newuser", "alice@example.com", "New", "pass", UserRole.DEVELOPER)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Email already in use");
    }

    @Test
    void updateUser_appliesNonNullFieldsOnly() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(developer));
        when(userRepository.save(any())).thenReturn(developer);

        // Only role is updated — fullName should stay "Alice"
        userService.updateUser(1L, new UpdateUserRequest(null, UserRole.ADMIN));

        assertThat(developer.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(developer.getFullName()).isEqualTo("Alice");
    }

    @Test
    void deleteUser_notFound_throws() {
        when(userRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> userService.deleteUser(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
