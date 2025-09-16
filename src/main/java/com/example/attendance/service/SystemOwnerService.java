package com.example.attendance.service;

import com.example.attendance.dto.UserRegistrationDto;
import com.example.attendance.dto.OrganizerDto;
import com.example.attendance.entity.Organizer;
import com.example.attendance.entity.User;
import com.example.attendance.exception.DuplicateEmailException;
import com.example.attendance.exception.OrganizerCreationException;
import com.example.attendance.mapper.OrganizerMapper;
import com.example.attendance.repository.OrganizerRepository;
import com.example.attendance.repository.UserRepository;
import com.example.attendance.security.JwtTokenProvider;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemOwnerService {

    private final UserRepository userRepository;
    private final OrganizerRepository organizerRepository;
    private final OrganizerMapper organizerMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final QRCodeService qrCodeService;

    @PostConstruct
    public void initSystemOwner() {
        if (!userRepository.existsByEmail("system@owner.com")) {
            // Generate QR code data for system owner
            String qrData = qrCodeService.generateQRCodeData(
                "0000", // System owner gets ID 0000
                "system@owner.com",
                "System",
                "Owner"
            );
            
            User systemOwner = User.builder()
                .userId("0000") // Add user ID
                .firstName("System")
                .lastName("Owner")
                .email("system@owner.com")
                .password(passwordEncoder.encode("ChangeThisPassword123!"))
                .birthday(LocalDate.now())
                .gender(User.Gender.UNSPECIFIED)
                .accountType(User.AccountType.SYSTEM_OWNER)
                .qrCodeData(qrData) // Add QR code data
                .qrCodeGenerated(true) // Mark as generated
                .isDeactivated(false) // Add required field
                .isDeleted(false) // Add required field
                .createdAt(LocalDateTime.now()) // Add required field
                .updatedAt(LocalDateTime.now()) // Add required field
                .build();
            
            User savedUser = userRepository.save(systemOwner);
            
            // Create default organization for the system owner
            try {
                createSystemOwnerOrganization(savedUser);
                log.info("Default organization created for system owner");
            } catch (Exception e) {
                log.error("Failed to create default organization for system owner", e);
            }
        }
    }

    @Transactional
    public OrganizerDto createSystemOwnerOrganization(User systemOwner) {
        try {
            log.info("Creating organization for system owner: {}", systemOwner.getEmail());
            
            if (organizerRepository.existsByUser(systemOwner)) {
                log.warn("Organization already exists for system owner: {}", systemOwner.getEmail());
                return organizerRepository.findByUser(systemOwner)
                    .map(organizerMapper::toDto)
                    .orElseThrow(() -> new OrganizerCreationException(
                        "Organization exists but could not be retrieved for system owner: " + systemOwner.getEmail()
                    ));
            }

            Organizer organizer = Organizer.builder()
                .user(systemOwner)
                .email(systemOwner.getEmail())
                .organizationName(generateSystemOwnerOrganizationName(systemOwner))
                .description("Default organization for system owner " + systemOwner.getFirstName() + " " + systemOwner.getLastName())
                .isActive(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
            
            Organizer savedOrganizer = organizerRepository.save(organizer);
            log.info("Successfully created organization for system owner with ID: {}", savedOrganizer.getId());
            
            return organizerMapper.toDto(savedOrganizer);
        } catch (Exception e) {
            String errorMsg = "Failed to create organization for system owner: " + systemOwner.getEmail();
            log.error(errorMsg, e);
            throw new OrganizerCreationException(errorMsg, e);
        }
    }

    private String generateSystemOwnerOrganizationName(User systemOwner) {
        return systemOwner.getFirstName() + " " + systemOwner.getLastName() + " System Organization";
    }

    @Transactional
    public User createSystemOwner(UserRegistrationDto registrationDto) {
        if (userRepository.existsByEmail(registrationDto.getEmail())) {
            throw new DuplicateEmailException("Email already exists");
        }

        // Generate QR code data for new system owner
        String qrData = qrCodeService.generateQRCodeData(
            registrationDto.getUserId(),
            registrationDto.getEmail(),
            registrationDto.getFirstName(),
            registrationDto.getLastName()
        );

        User systemOwner = User.builder()
            .userId(registrationDto.getUserId()) // Add user ID from DTO
            .firstName(registrationDto.getFirstName())
            .lastName(registrationDto.getLastName())
            .email(registrationDto.getEmail())
            .password(passwordEncoder.encode(registrationDto.getPassword()))
            .birthday(registrationDto.getBirthday())
            .gender(registrationDto.getGender())
            .accountType(User.AccountType.SYSTEM_OWNER)
            .qrCodeData(qrData) // Add QR code data
            .qrCodeGenerated(true) // Mark as generated
            .isDeactivated(false) // Add required field
            .isDeleted(false) // Add required field
            .createdAt(LocalDateTime.now()) // Add required field
            .updatedAt(LocalDateTime.now()) // Add required field
            .build();

        User savedUser = userRepository.save(systemOwner);
        
        // Create default organization for the new system owner
        try {
            createSystemOwnerOrganization(savedUser);
            log.info("Default organization created for new system owner: {}", savedUser.getEmail());
        } catch (Exception e) {
            log.error("Failed to create default organization for new system owner: {}", savedUser.getEmail(), e);
            // Don't throw exception - user was created successfully
        }
        
        return savedUser;
    }
}