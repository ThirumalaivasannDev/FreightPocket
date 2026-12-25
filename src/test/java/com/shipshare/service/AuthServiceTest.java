package com.shipshare.service;

import com.shipshare.dto.RegisterDto;
import com.shipshare.entity.User;
import com.shipshare.enums.Role;
import com.shipshare.exception.DuplicateEmailException;
import com.shipshare.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthService authService;

    @Test
    void shouldRegisterUserWithEncodedPasswordAndNormalizedEmail() {
        RegisterDto dto = new RegisterDto();
        dto.setName("  Ananya Rao  ");
        dto.setEmail("  Ananya@ShipShare.COM ");
        dto.setPassword("secret123");
        dto.setConfirmPassword("secret123");
        dto.setRole(Role.EXPORTER);
        dto.setCompanyName("Deccan Textiles");

        when(userRepository.existsByEmail("ananya@shipshare.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("$2a$10$encodedBcryptHash");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User saved = authService.registerUser(dto);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User persisted = captor.getValue();

        assertThat(persisted.getEmail()).isEqualTo("ananya@shipshare.com");
        assertThat(persisted.getName()).isEqualTo("Ananya Rao");
        assertThat(persisted.getPassword()).isEqualTo("$2a$10$encodedBcryptHash");
        assertThat(persisted.getPassword()).isNotEqualTo("secret123");
        assertThat(saved.getRole()).isEqualTo(Role.EXPORTER);
    }

    @Test
    void shouldThrowDuplicateEmailExceptionWhenEmailAlreadyExists() {
        RegisterDto dto = new RegisterDto();
        dto.setName("Duplicate User");
        dto.setEmail("EXISTS@shipshare.com");
        dto.setPassword("secret123");
        dto.setConfirmPassword("secret123");
        dto.setRole(Role.PROVIDER);

        when(userRepository.existsByEmail("exists@shipshare.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.registerUser(dto))
                .isInstanceOf(DuplicateEmailException.class)
                .hasMessageContaining("already exists");

        verify(userRepository, never()).save(any(User.class));
        verify(passwordEncoder, never()).encode(any());
    }
}
