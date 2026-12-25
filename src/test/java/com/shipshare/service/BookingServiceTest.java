package com.shipshare.service;

import com.shipshare.dto.BookingFormDto;
import com.shipshare.entity.Booking;
import com.shipshare.entity.Container;
import com.shipshare.entity.User;
import com.shipshare.enums.BookingStatus;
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
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private ContainerRepository containerRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private BookingService bookingService;

    private User sampleUser(Long id, Role role) {
        return User.builder()
                .id(id)
                .name("Test User " + id)
                .email("user" + id + "@shipshare.test")
                .password("$2a$10$hash")
                .role(role)
                .build();
    }

    private Container sampleContainer(String total, String available, String price) {
        return Container.builder()
                .id(10L)
                .provider(sampleUser(1L, Role.PROVIDER))
                .origin("Mumbai")
                .destination("Dubai")
                .departureDate(LocalDate.now().plusDays(10))
                .containerType("40FT")
                .totalCapacityCbm(new BigDecimal(total))
                .availableCapacityCbm(new BigDecimal(available))
                .pricePerCbm(new BigDecimal(price))
                .active(true)
                .build();
    }

    @Test
    void createBookingShouldComputePriceSnapshotAndReduceCapacity() {
        User exporter = sampleUser(2L, Role.EXPORTER);
        Container container = sampleContainer("50.00", "12.00", "100.10");
        BookingFormDto dto = new BookingFormDto();
        dto.setRequestedCbm(new BigDecimal("2.50"));

        when(userRepository.findById(2L)).thenReturn(Optional.of(exporter));
        when(containerRepository.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(container));
        when(bookingRepository.existsByContainerAndExporterAndStatusIn(any(), any(), anyCollection()))
                .thenReturn(false);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking saved = inv.getArgument(0);
            saved.setId(99L);
            return saved;
        });

        Long bookingId = bookingService.createBooking(2L, 10L, dto);

        assertThat(bookingId).isEqualTo(99L);
        assertThat(container.getAvailableCapacityCbm()).isEqualByComparingTo("9.50");

        ArgumentCaptor<Booking> captor = ArgumentCaptor.forClass(Booking.class);
        verify(bookingRepository).save(captor.capture());
        assertThat(captor.getValue().getTotalPrice()).isEqualByComparingTo("250.25");
        assertThat(captor.getValue().getStatus()).isEqualTo(BookingStatus.PENDING);
    }

    @Test
    void createBookingAboveAvailableCapacityShouldThrowAndNotModifyContainer() {
        User exporter = sampleUser(2L, Role.EXPORTER);
        Container container = sampleContainer("50.00", "5.00", "100.00");
        BookingFormDto dto = new BookingFormDto();
        dto.setRequestedCbm(new BigDecimal("8.00"));

        when(userRepository.findById(2L)).thenReturn(Optional.of(exporter));
        when(containerRepository.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(container));

        assertThatThrownBy(() -> bookingService.createBooking(2L, 10L, dto))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("5.00 CBM available");

        assertThat(container.getAvailableCapacityCbm()).isEqualByComparingTo("5.00");
        verify(containerRepository, never()).save(any(Container.class));
        verify(bookingRepository, never()).save(any(Booking.class));
    }

    @Test
    void rejectBookingShouldRestoreCapacity() {
        User provider = sampleUser(1L, Role.PROVIDER);
        Container container = sampleContainer("50.00", "10.00", "80.00");
        Booking booking = Booking.builder()
                .id(55L)
                .container(container)
                .exporter(sampleUser(2L, Role.EXPORTER))
                .requestedCbm(new BigDecimal("4.00"))
                .totalPrice(new BigDecimal("320.00"))
                .status(BookingStatus.PENDING)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(provider));
        when(bookingRepository.findByIdAndContainerProvider(55L, provider)).thenReturn(Optional.of(booking));

        bookingService.rejectBooking(1L, 55L);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.REJECTED);
        assertThat(container.getAvailableCapacityCbm()).isEqualByComparingTo("14.00");
        verify(containerRepository).save(container);
        verify(bookingRepository).save(booking);
    }

    @Test
    void cancelBookingByDifferentExporterShouldThrowResourceNotFoundException() {
        User otherExporter = sampleUser(3L, Role.EXPORTER);
        when(userRepository.findById(3L)).thenReturn(Optional.of(otherExporter));
        when(bookingRepository.findByIdAndExporter(55L, otherExporter)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bookingService.cancelBooking(3L, 55L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(bookingRepository, never()).save(any(Booking.class));
    }
}
