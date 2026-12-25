package com.shipshare.repository;

import com.shipshare.entity.Booking;
import com.shipshare.entity.Container;
import com.shipshare.entity.User;
import com.shipshare.enums.BookingStatus;
import com.shipshare.enums.Role;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
// Run against the configured PostgreSQL database instead of an embedded replacement.
// @DataJpaTest rolls back each test transaction automatically, so test rows are not left behind.
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class DataModelSmokeTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ContainerRepository containerRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void shouldSaveAndReadProviderContainerExporterAndBooking() {
        User provider = userRepository.saveAndFlush(User.builder()
                .name("Ravi Kumar")
                .email("provider@shipshare.test")
                .password("$2a$10$placeholderBcryptHash")
                .role(Role.PROVIDER)
                .companyName("OceanLine Consolidators")
                .build());

        Container container = containerRepository.saveAndFlush(Container.builder()
                .provider(provider)
                .origin("Chennai")
                .destination("Rotterdam")
                .departureDate(LocalDate.of(2027, 1, 15))
                .containerType("40FT")
                .totalCapacityCbm(new BigDecimal("67.00"))
                .availableCapacityCbm(new BigDecimal("40.00"))
                .pricePerCbm(new BigDecimal("85.50"))
                .build());

        User exporter = userRepository.saveAndFlush(User.builder()
                .name("Ananya Rao")
                .email("exporter@shipshare.test")
                .password("$2a$10$placeholderBcryptHash")
                .role(Role.EXPORTER)
                .companyName("Deccan Textiles")
                .build());

        Booking booking = bookingRepository.saveAndFlush(Booking.builder()
                .container(container)
                .exporter(exporter)
                .requestedCbm(new BigDecimal("10.00"))
                .totalPrice(new BigDecimal("855.00"))
                .build());

        // Clear Hibernate's first-level cache so reads below run real SQL SELECT queries.
        entityManager.clear();

        assertThat(userRepository.existsByEmail("provider@shipshare.test")).isTrue();
        User foundProvider = userRepository.findByEmail("provider@shipshare.test").orElseThrow();
        assertThat(foundProvider.getRole()).isEqualTo(Role.PROVIDER);
        assertThat(foundProvider.getCreatedAt()).isNotNull();

        List<Container> providerContainers = containerRepository.findByProvider(foundProvider);
        assertThat(providerContainers).hasSize(1);
        Container foundContainer = providerContainers.get(0);
        assertThat(foundContainer.isActive()).isTrue();
        assertThat(foundContainer.getVersion()).isEqualTo(0L);
        assertThat(foundContainer.getAvailableCapacityCbm()).isEqualByComparingTo("40.00");
        assertThat(foundContainer.getCreatedAt()).isNotNull();

        User foundExporter = userRepository.findByEmail("exporter@shipshare.test").orElseThrow();
        List<Booking> exporterBookings = bookingRepository.findByExporter(foundExporter);
        assertThat(exporterBookings).hasSize(1);
        Booking foundBooking = exporterBookings.get(0);
        assertThat(foundBooking.getId()).isEqualTo(booking.getId());
        assertThat(foundBooking.getStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(foundBooking.getVersion()).isEqualTo(0L);
        assertThat(foundBooking.getTotalPrice()).isEqualByComparingTo("855.00");
        assertThat(foundBooking.getCreatedAt()).isNotNull();
        assertThat(foundBooking.getUpdatedAt()).isNotNull();

        List<Booking> providerBookings = bookingRepository.findByContainerProvider(foundProvider);
        assertThat(providerBookings).hasSize(1);
        assertThat(providerBookings.get(0).getId()).isEqualTo(booking.getId());
    }

    @Test
    void shouldRejectDuplicateUserEmail() {
        userRepository.saveAndFlush(User.builder()
                .name("First User")
                .email("dup@shipshare.test")
                .password("$2a$10$hash1")
                .role(Role.EXPORTER)
                .build());

        User duplicate = User.builder()
                .name("Second User")
                .email("dup@shipshare.test")
                .password("$2a$10$hash2")
                .role(Role.PROVIDER)
                .build();

        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
