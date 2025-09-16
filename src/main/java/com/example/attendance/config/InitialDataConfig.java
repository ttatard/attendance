package com.example.attendance.config;

import com.example.attendance.entity.User;
import com.example.attendance.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Configuration
@RequiredArgsConstructor
public class InitialDataConfig {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @PostConstruct
    public void init() {
        // Create default admin user if not exists
        if (userRepository.findByEmail("attendance.admin@gmail.com").isEmpty()) {
            User admin = User.builder()
                    .userId("0001") // Add user ID
                    .firstName("Admin")
                    .lastName("User")
                    .email("attendance.admin@gmail.com")
                    .password(passwordEncoder.encode("attendance123"))
                    .birthday(LocalDate.of(1990, 1, 1))
                    .gender(User.Gender.UNSPECIFIED)
                    .accountType(User.AccountType.ADMIN)
                    .isDeactivated(false)
                    .isDeleted(false)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();
            userRepository.save(admin);
        }

        // Create default regular user if not exists
        if (userRepository.findByEmail("attendance.user@gmail.com").isEmpty()) {
            User user = User.builder()
                    .userId("0002") // Add user ID
                    .firstName("Regular")
                    .lastName("User")
                    .email("attendance.user@gmail.com")
                    .password(passwordEncoder.encode("attendance123"))
                    .birthday(LocalDate.of(1995, 1, 1))
                    .gender(User.Gender.UNSPECIFIED)
                    .accountType(User.AccountType.USER)
                    .isDeactivated(false)
                    .isDeleted(false)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();
            userRepository.save(user);
        }

        // Create default system owner if not exists
        if (userRepository.findByEmail("attendance.system@gmail.com").isEmpty()) {
            User systemOwner = User.builder()
                    .userId("0003") // Add user ID
                    .firstName("System")
                    .lastName("Owner")
                    .email("attendance.system@gmail.com")
                    .password(passwordEncoder.encode("attendance123"))
                    .birthday(LocalDate.of(1985, 1, 1))
                    .gender(User.Gender.UNSPECIFIED)
                    .accountType(User.AccountType.SYSTEM_OWNER)
                    .isDeactivated(false)
                    .isDeleted(false)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();
            userRepository.save(systemOwner);
        }
    }
}