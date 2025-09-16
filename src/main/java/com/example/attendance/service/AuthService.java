package com.example.attendance.service;

import com.example.attendance.dto.LoginRequestDto;
import com.example.attendance.dto.LoginResponseDto;
import com.example.attendance.dto.UserRegistrationDto;
import com.example.attendance.dto.UserResponseDto;
import com.example.attendance.dto.ReactivationRequest;
import com.example.attendance.dto.OrganizerDto;
import com.example.attendance.entity.User;
import com.example.attendance.entity.Organizer;
import com.example.attendance.exception.DuplicateEmailException;
import com.example.attendance.repository.UserRepository;
import com.example.attendance.repository.OrganizerRepository;
import com.example.attendance.mapper.OrganizerMapper;
import com.example.attendance.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final OrganizerRepository organizerRepository;
    private final OrganizerMapper organizerMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final QRCodeService qrCodeService;

    @Transactional
    public UserResponseDto registerUser(UserRegistrationDto registrationDto) {
        log.info("Starting registration process for email: {}", registrationDto.getEmail());
        
        // Check if email already exists
        if (userRepository.existsByEmail(registrationDto.getEmail().toLowerCase())) {
            log.error("Registration failed - email already exists: {}", registrationDto.getEmail());
            throw new DuplicateEmailException("Email already exists: " + registrationDto.getEmail());
        }

        // Check if user ID already exists (shouldn't happen with proper generation)
        if (userRepository.existsByUserId(registrationDto.getUserId())) {
            log.error("Registration failed - user ID already exists: {}", registrationDto.getUserId());
            throw new IllegalStateException("User ID already exists: " + registrationDto.getUserId());
        }

        // Generate QR code data
        String qrData = qrCodeService.generateQRCodeData(
            registrationDto.getUserId(),
            registrationDto.getEmail(),
            registrationDto.getFirstName(),
            registrationDto.getLastName()
        );

        // Create new user
        User newUser = User.builder()
                .userId(registrationDto.getUserId())
                .firstName(registrationDto.getFirstName())
                .lastName(registrationDto.getLastName())
                .email(registrationDto.getEmail().toLowerCase())
                .password(passwordEncoder.encode(registrationDto.getPassword()))
                .birthday(registrationDto.getBirthday())
                .gender(registrationDto.getGender())
                .accountType(registrationDto.getAccountType())
                .qrCodeData(qrData)
                .qrCodeGenerated(true)
                .isDeactivated(false)
                .isDeleted(false)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        log.debug("Saving new user to database: {}", newUser.getEmail());
        User savedUser = userRepository.save(newUser);
        log.info("User saved successfully with ID: {}", savedUser.getId());

        // AUTO-CREATE ORGANIZATION FOR ADMIN USERS
        if (savedUser.getAccountType() == User.AccountType.ADMIN) {
            try {
                log.info("Creating default organization for admin user: {}", savedUser.getEmail());
                
                Organizer organizer = Organizer.builder()
                    .user(savedUser)
                    .email(savedUser.getEmail())
                    .organizationName(generateDefaultOrganizationName(savedUser))
                    .description(generateDefaultDescription(savedUser))
                    .contactNumber("")
                    .website("")
                    .address("")
                    .isActive(true)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();
                
                Organizer savedOrganizer = organizerRepository.save(organizer);
                log.info("Successfully created organization with ID: {} for admin user: {}", 
                        savedOrganizer.getId(), savedUser.getEmail());
                        
            } catch (Exception e) {
                log.error("Failed to create organization for admin user: {}", savedUser.getEmail(), e);
                // Note: We don't throw the exception here to avoid failing the entire registration
                // The organization can be created later if needed
            }
        }

        return UserResponseDto.builder()
                .id(savedUser.getId())
                .userId(savedUser.getUserId())
                .firstName(savedUser.getFirstName())
                .lastName(savedUser.getLastName())
                .email(savedUser.getEmail())
                .birthday(savedUser.getBirthday())
                .gender(savedUser.getGender())
                .accountType(savedUser.getAccountType())
                .isDeactivated(savedUser.isDeactivated())
                .isDeleted(savedUser.isDeleted())
                .createdAt(savedUser.getCreatedAt())
                .updatedAt(savedUser.getUpdatedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public LoginResponseDto login(LoginRequestDto loginRequest) {
        log.info("Login attempt for email: {}", loginRequest.getEmail());
        
        // Find user by email
        User user = userRepository.findByEmail(loginRequest.getEmail().toLowerCase())
                .orElseThrow(() -> {
                    log.warn("Login failed - user not found: {}", loginRequest.getEmail());
                    return new BadCredentialsException("Invalid credentials");
                });

        // Check if account is deleted
        if (user.isDeleted()) {
            log.warn("Login failed - account deleted: {}", loginRequest.getEmail());
            throw new BadCredentialsException("Account not found");
        }

        // Verify password
        if (!passwordEncoder.matches(loginRequest.getPassword(), user.getPassword())) {
            log.warn("Login failed - invalid password for: {}", loginRequest.getEmail());
            throw new BadCredentialsException("Invalid credentials");
        }

        // Check if account is deactivated
        if (user.isDeactivated()) {
            log.info("Login attempt for deactivated account: {}", loginRequest.getEmail());
            return LoginResponseDto.builder()
                    .email(user.getEmail())
                    .isDeactivated(true)
                    .build();
        }

        // Generate JWT token
        String token = jwtTokenProvider.generateToken(
                user.getEmail(),
                user.getAccountType().name(),
                user.getId()
        );

        log.info("Login successful for: {}", loginRequest.getEmail());

        return LoginResponseDto.builder()
                .token(token)
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .birthday(user.getBirthday())
                .gender(user.getGender())
                .accountType(user.getAccountType())
                .userId(user.getUserId())
                .isDeactivated(false)
                .build();
    }

    @Transactional
    public UserResponseDto registerSystemOwner(UserRegistrationDto registrationDto) {
        log.info("Starting system owner registration for email: {}", registrationDto.getEmail());
        
        // Check if email already exists
        if (userRepository.existsByEmail(registrationDto.getEmail().toLowerCase())) {
            log.error("System owner registration failed - email already exists: {}", registrationDto.getEmail());
            throw new DuplicateEmailException("Email already exists: " + registrationDto.getEmail());
        }

        // Check if user ID already exists
        if (userRepository.existsByUserId(registrationDto.getUserId())) {
            log.error("System owner registration failed - user ID already exists: {}", registrationDto.getUserId());
            throw new IllegalStateException("User ID already exists: " + registrationDto.getUserId());
        }

        // Generate QR code data
        String qrData = qrCodeService.generateQRCodeData(
            registrationDto.getUserId(),
            registrationDto.getEmail(),
            registrationDto.getFirstName(),
            registrationDto.getLastName()
        );

        // Create system owner user
        User systemOwner = User.builder()
                .userId(registrationDto.getUserId())
                .firstName(registrationDto.getFirstName())
                .lastName(registrationDto.getLastName())
                .email(registrationDto.getEmail().toLowerCase())
                .password(passwordEncoder.encode(registrationDto.getPassword()))
                .birthday(registrationDto.getBirthday())
                .gender(registrationDto.getGender())
                .accountType(User.AccountType.SYSTEM_OWNER)
                .qrCodeData(qrData)
                .qrCodeGenerated(true)
                .isDeactivated(false)
                .isDeleted(false)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        log.debug("Saving new system owner to database: {}", systemOwner.getEmail());
        User savedUser = userRepository.save(systemOwner);
        log.info("System owner saved successfully with ID: {}", savedUser.getId());

        // AUTO-CREATE ORGANIZATION FOR SYSTEM OWNER
        try {
            log.info("Creating default organization for system owner: {}", savedUser.getEmail());
            
            Organizer organizer = Organizer.builder()
                .user(savedUser)
                .email(savedUser.getEmail())
                .organizationName(generateSystemOwnerOrganizationName(savedUser))
                .description("Default organization for system owner " + savedUser.getFirstName() + " " + savedUser.getLastName())
                .contactNumber("")
                .website("")
                .address("")
                .isActive(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
            
            Organizer savedOrganizer = organizerRepository.save(organizer);
            log.info("Successfully created organization with ID: {} for system owner: {}", 
                    savedOrganizer.getId(), savedUser.getEmail());
                    
        } catch (Exception e) {
            log.error("Failed to create organization for system owner: {}", savedUser.getEmail(), e);
            // Note: We don't throw the exception here to avoid failing the entire registration
        }

        return UserResponseDto.builder()
                .id(savedUser.getId())
                .userId(savedUser.getUserId())
                .firstName(savedUser.getFirstName())
                .lastName(savedUser.getLastName())
                .email(savedUser.getEmail())
                .birthday(savedUser.getBirthday())
                .gender(savedUser.getGender())
                .accountType(savedUser.getAccountType())
                .isDeactivated(savedUser.isDeactivated())
                .isDeleted(savedUser.isDeleted())
                .createdAt(savedUser.getCreatedAt())
                .updatedAt(savedUser.getUpdatedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public LoginResponseDto verifyToken(String token) {
        try {
            boolean isValid = jwtTokenProvider.validateToken(token);
            if (!isValid) {
                log.warn("Token validation failed");
                return LoginResponseDto.builder()
                        .isDeactivated(false)
                        .build();
            }
            
            String email = jwtTokenProvider.extractUsername(token);
            User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> {
                        log.warn("User not found for token: {}", email);
                        return new BadCredentialsException("User not found");
                    });
            
            // Extract account type from token claims to ensure it matches what's in the token
            String accountTypeFromToken = jwtTokenProvider.getAccountTypeFromToken(token);
            User.AccountType accountType = accountTypeFromToken != null ? 
                User.AccountType.valueOf(accountTypeFromToken) : user.getAccountType();
            
            log.debug("Token verification successful for user: {}, account type: {}", email, accountType);
            
            return LoginResponseDto.builder()
                    .token(token)
                    .email(user.getEmail())
                    .firstName(user.getFirstName())
                    .lastName(user.getLastName())
                    .birthday(user.getBirthday())
                    .gender(user.getGender())
                    .accountType(accountType)
                    .userId(user.getUserId())
                    .isDeactivated(user.isDeactivated())
                    .build();
                    
        } catch (Exception e) {
            log.error("Token verification failed: {}", e.getMessage(), e);
            return LoginResponseDto.builder()
                    .isDeactivated(false)
                    .build();
        }
    }

    @Transactional
    public void changePassword(String email, String currentPassword, String newPassword) {
        log.info("Changing password for user: {}", email);
        
        User user = userRepository.findByEmail(email.toLowerCase())
                .orElseThrow(() -> {
                    log.warn("Password change failed - user not found: {}", email);
                    return new BadCredentialsException("User not found");
                });

        if (user.isDeleted()) {
            log.warn("Password change failed - account deleted: {}", email);
            throw new BadCredentialsException("Account not found");
        }

        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            log.warn("Password change failed - current password incorrect for: {}", email);
            throw new BadCredentialsException("Current password is incorrect");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        user.setUpdatedAt(LocalDateTime.now());
        
        userRepository.save(user);
        log.info("Password changed successfully for: {}", email);
    }

    @Transactional
    public LoginResponseDto reactivateAccount(ReactivationRequest request) {
        log.info("Reactivating account for email: {}", request.getEmail());
        
        User user = userRepository.findByEmail(request.getEmail().toLowerCase())
                .orElseThrow(() -> {
                    log.warn("Reactivation failed - user not found: {}", request.getEmail());
                    return new BadCredentialsException("User not found");
                });

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            log.warn("Reactivation failed - invalid password for: {}", request.getEmail());
            throw new BadCredentialsException("Invalid credentials");
        }

        if (!user.isDeactivated()) {
            log.info("Account is already active: {}", request.getEmail());
            // Generate token for already active account
            String token = jwtTokenProvider.generateToken(
                user.getEmail(),
                user.getAccountType().name(),
                user.getId()
            );
            
            return LoginResponseDto.builder()
                    .token(token)
                    .email(user.getEmail())
                    .firstName(user.getFirstName())
                    .lastName(user.getLastName())
                    .birthday(user.getBirthday())
                    .gender(user.getGender())
                    .accountType(user.getAccountType())
                    .userId(user.getUserId())
                    .isDeactivated(false)
                    .build();
        }

        user.setDeactivated(false);
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);

        log.info("Account reactivated successfully for: {}", request.getEmail());
        
        // Generate new token after reactivation
        String token = jwtTokenProvider.generateToken(
            user.getEmail(),
            user.getAccountType().name(),
            user.getId()
        );

        return LoginResponseDto.builder()
                .token(token)
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .birthday(user.getBirthday())
                .gender(user.getGender())
                .accountType(user.getAccountType())
                .userId(user.getUserId())
                .isDeactivated(false)
                .build();
    }

    @Transactional(readOnly = true)
    public boolean validateCredentials(String email, String password) {
        log.debug("Validating credentials for email: {}", email);
        
        User user = userRepository.findByEmail(email.toLowerCase())
                .orElseThrow(() -> {
                    log.warn("Credential validation failed - user not found: {}", email);
                    return new BadCredentialsException("Invalid credentials");
                });

        if (user.isDeleted()) {
            log.warn("Credential validation failed - account deleted: {}", email);
            return false;
        }

        boolean isValid = passwordEncoder.matches(password, user.getPassword());
        
        if (!isValid) {
            log.warn("Credential validation failed - invalid password for: {}", email);
        } else {
            log.debug("Credential validation successful for: {}", email);
        }
        
        return isValid;
    }

    @Transactional(readOnly = true)
    public UserResponseDto getUserProfile(String email) {
        log.debug("Fetching user profile for: {}", email);
        
        User user = userRepository.findByEmail(email.toLowerCase())
                .orElseThrow(() -> {
                    log.warn("Profile fetch failed - user not found: {}", email);
                    return new BadCredentialsException("User not found");
                });

        if (user.isDeleted()) {
            log.warn("Profile fetch failed - account deleted: {}", email);
            throw new BadCredentialsException("Account not found");
        }

        return UserResponseDto.builder()
                .id(user.getId())
                .userId(user.getUserId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .birthday(user.getBirthday())
                .gender(user.getGender())
                .accountType(user.getAccountType())
                .isDeactivated(user.isDeactivated())
                .isDeleted(user.isDeleted())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }

    @Transactional
    public void updateUserPassword(String email, String newPassword) {
        log.info("Updating password for user: {}", email);
        
        User user = userRepository.findByEmail(email.toLowerCase())
                .orElseThrow(() -> {
                    log.warn("Password update failed - user not found: {}", email);
                    return new BadCredentialsException("User not found");
                });

        if (user.isDeleted()) {
            log.warn("Password update failed - account deleted: {}", email);
            throw new BadCredentialsException("Account not found");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        user.setUpdatedAt(LocalDateTime.now());
        
        userRepository.save(user);
        log.info("Password updated successfully for: {}", email);
    }

    @Transactional(readOnly = true)
    public boolean isEmailAvailable(String email) {
        boolean available = !userRepository.existsByEmail(email.toLowerCase());
        log.debug("Email availability check for {}: {}", email, available ? "available" : "taken");
        return available;
    }

    @Transactional(readOnly = true)
    public boolean isUserIdAvailable(String userId) {
        boolean available = !userRepository.existsByUserId(userId);
        log.debug("User ID availability check for {}: {}", userId, available ? "available" : "taken");
        return available;
    }

    // Helper methods for organization name generation
    private String generateDefaultOrganizationName(User user) {
        return user.getFirstName() + " " + user.getLastName() + "'s Organization";
    }

    private String generateDefaultDescription(User user) {
        return "Default organization profile for " + user.getFirstName() + " " + user.getLastName();
    }

    private String generateSystemOwnerOrganizationName(User systemOwner) {
        return systemOwner.getFirstName() + " " + systemOwner.getLastName() + " System Organization";
    }
}