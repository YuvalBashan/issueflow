package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.entity.User;
import com.att.tdp.issueflow.entity.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    // Spring Data derives the SQL from the method name — no @Query needed.
    // SELECT * FROM users WHERE username = ? LIMIT 1
    Optional<User> findByUsername(String username);

    // SELECT * FROM users WHERE email = ? LIMIT 1
    Optional<User> findByEmail(String email);

    // SELECT COUNT(*) > 0 FROM users WHERE username = ?
    // Used for uniqueness checks before insert — cheaper than loading the full entity.
    boolean existsByUsername(String username);

    // SELECT COUNT(*) > 0 FROM users WHERE email = ?
    boolean existsByEmail(String email);

    // Used by auto-assignment to find all candidate developers
    List<User> findByRole(UserRole role);

    // Case-insensitive lookup for @mention parsing — @Admin and @admin both resolve to the same user
    Optional<User> findByUsernameIgnoreCase(String username);
}
