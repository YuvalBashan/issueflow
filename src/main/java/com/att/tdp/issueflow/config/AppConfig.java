package com.att.tdp.issueflow.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

// Defines infrastructure beans that don't belong to a specific feature.
// PasswordEncoder lives here for now; when §2.2 (JWT auth) is implemented,
// it can be moved into SecurityConfig if preferred.
@Configuration
public class AppConfig {

    // BCrypt is the standard for password hashing — it's slow by design (work factor = 10)
    // to make brute-force attacks expensive, and it embeds the salt in the hash itself.
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
