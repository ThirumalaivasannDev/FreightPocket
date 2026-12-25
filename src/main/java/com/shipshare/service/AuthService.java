package com.shipshare.service;

import com.shipshare.dto.RegisterDto;
import com.shipshare.entity.User;
import com.shipshare.enums.Role;
import com.shipshare.exception.DuplicateEmailException;
import com.shipshare.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public User registerUser(RegisterDto dto) {
        String normalizedEmail = dto.getEmail().trim().toLowerCase(Locale.ROOT);

        // Server-side guard: only EXPORTER or PROVIDER may self-register (no ADMIN role exists).
        if (dto.getRole() != Role.EXPORTER && dto.getRole() != Role.PROVIDER) {
            throw new IllegalArgumentException("Invalid role selected");
        }

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateEmailException("An account with this email already exists");
        }

        String companyName = (dto.getCompanyName() == null || dto.getCompanyName().isBlank())
                ? null
                : dto.getCompanyName().trim();

        User user = User.builder()
                .name(dto.getName().trim())
                .email(normalizedEmail)
                .password(passwordEncoder.encode(dto.getPassword()))
                .role(dto.getRole())
                .companyName(companyName)
                .build();

        return userRepository.save(user);
    }
}
