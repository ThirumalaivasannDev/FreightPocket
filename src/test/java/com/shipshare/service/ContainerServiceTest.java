package com.shipshare.service;

import com.shipshare.dto.ContainerFormDto;
import com.shipshare.dto.ContainerViewDto;
import com.shipshare.entity.Container;
import com.shipshare.entity.User;
import com.shipshare.enums.Role;
import com.shipshare.exception.BusinessRuleException;
import com.shipshare.exception.ResourceNotFoundException;
import com.shipshare.repository.BookingRepository;
import com.shipshare.repository.ContainerRepository;
import com.shipshare.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContainerServiceTest {

    @Mock
    private ContainerRepository containerRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ContainerService containerService;

    private User sampleProvider(Long id) {
        return User.builder()
                .id(id)
                .name("Ravi Kumar")
                .email("provider@shipshare.test")
                .password("$2a$10$hash")
                .role(Role.PROVIDER)
                .build();
    }

    private ContainerFormDto sampleForm(String totalCapacity) {
        ContainerFormDto dto = new ContainerFormDto();
        dto.setOrigin("Chennai");
        dto.setDestination("Rotterdam");
        dto.setDepartureDate(LocalDate.now().plusDays(14));
        dto.setContainerType("40FT");
        dto.setTotalCapacityCbm(new BigDecimal(totalCapacity));
        dto.setPricePerCbm(new BigDecimal("85.50"));
        dto.setActive(true);
        return dto;
    }

    @Test
    void createShouldSetAvailableCapacityEqualToTotalCapacity() {
        User provider = sampleProvider(1L);
        ContainerFormDto form = sampleForm("67.00");

        when(userRepository.findById(1L)).thenReturn(Optional.of(provider));
        when(containerRepository.save(any(Container.class))).thenAnswer(inv -> {
            Container saved = inv.getArgument(0);
            saved.setId(10L);
            return saved;
        });

        ContainerViewDto result = containerService.createContainer(1L, form);

        ArgumentCaptor<Container> captor = ArgumentCaptor.forClass(Container.class);
        verify(containerRepository).save(captor.capture());
        Container persisted = captor.getValue();

        assertThat(persisted.getAvailableCapacityCbm()).isEqualByComparingTo("67.00");
        assertThat(persisted.getTotalCapacityCbm()).isEqualByComparingTo("67.00");
        assertThat(persisted.isActive()).isTrue();
        assertThat(result.getId()).isEqualTo(10L);
    }

    @Test
    void updateByNonOwnerShouldThrowResourceNotFoundException() {
        User otherProvider = sampleProvider(2L);
        when(userRepository.findById(2L)).thenReturn(Optional.of(otherProvider));
        when(containerRepository.findByIdAndProvider(10L, otherProvider)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> containerService.updateContainer(2L, 10L, sampleForm("70.00")))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(containerRepository, never()).save(any(Container.class));
    }

    @Test
    void updateWithTotalBelowBookedCapacityShouldThrowBusinessRuleException() {
        User provider = sampleProvider(1L);
        Container existing = Container.builder()
                .id(10L)
                .provider(provider)
                .origin("Chennai")
                .destination("Rotterdam")
                .departureDate(LocalDate.now().plusDays(14))
                .containerType("40FT")
                .totalCapacityCbm(new BigDecimal("50.00"))
                .availableCapacityCbm(new BigDecimal("20.00")) // 30.00 CBM already booked
                .pricePerCbm(new BigDecimal("85.50"))
                .active(true)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(provider));
        when(containerRepository.findByIdAndProvider(10L, provider)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> containerService.updateContainer(1L, 10L, sampleForm("25.00")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("30.00");

        verify(containerRepository, never()).save(any(Container.class));
    }

    @Test
    void updateWithLargerTotalShouldAdjustAvailableCapacityCorrectly() {
        User provider = sampleProvider(1L);
        Container existing = Container.builder()
                .id(10L)
                .provider(provider)
                .origin("Chennai")
                .destination("Rotterdam")
                .departureDate(LocalDate.now().plusDays(14))
                .containerType("40FT")
                .totalCapacityCbm(new BigDecimal("50.00"))
                .availableCapacityCbm(new BigDecimal("20.00")) // 30.00 CBM already booked
                .pricePerCbm(new BigDecimal("85.50"))
                .active(true)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(provider));
        when(containerRepository.findByIdAndProvider(10L, provider)).thenReturn(Optional.of(existing));
        when(containerRepository.save(any(Container.class))).thenAnswer(inv -> inv.getArgument(0));

        ContainerViewDto updated = containerService.updateContainer(1L, 10L, sampleForm("65.00"));

        assertThat(updated.getTotalCapacityCbm()).isEqualByComparingTo("65.00");
        assertThat(updated.getAvailableCapacityCbm()).isEqualByComparingTo("35.00");
    }

    @Test
    void deleteContainerWithBookingsShouldThrowBusinessRuleException() {
        User provider = sampleProvider(1L);
        Container existing = Container.builder()
                .id(10L)
                .provider(provider)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(provider));
        when(containerRepository.findByIdAndProvider(10L, provider)).thenReturn(Optional.of(existing));
        when(bookingRepository.existsByContainer(existing)).thenReturn(true);

        assertThatThrownBy(() -> containerService.deleteContainer(1L, 10L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Mark it inactive instead");

        verify(containerRepository, never()).delete(any(Container.class));
    }
}
