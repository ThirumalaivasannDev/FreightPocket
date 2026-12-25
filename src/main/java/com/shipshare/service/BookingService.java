package com.shipshare.service;

import com.shipshare.dto.BookingFormDto;
import com.shipshare.dto.BookingViewDto;
import com.shipshare.entity.Booking;
import com.shipshare.entity.Container;
import com.shipshare.entity.User;
import com.shipshare.enums.BookingStatus;
import com.shipshare.exception.BusinessRuleException;
import com.shipshare.exception.ResourceNotFoundException;
import com.shipshare.repository.BookingRepository;
import com.shipshare.repository.ContainerRepository;
import com.shipshare.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class BookingService {

    private static final Set<BookingStatus> OPEN_STATUSES = Set.of(
            BookingStatus.PENDING,
            BookingStatus.CONFIRMED
    );

    private final BookingRepository bookingRepository;
    private final ContainerRepository containerRepository;
    private final UserRepository userRepository;

    // Optimistic locking note: Container and Booking both carry @Version.
    // Hibernate checks the version column in the UPDATE statement at transaction COMMIT time,
    // so ObjectOptimisticLockingFailureException is thrown AFTER this method returns.
    // Do NOT swallow it here — handle it in the controller (global handler arrives in Phase 6).
    @Transactional
    public Long createBooking(Long exporterId, Long containerId, BookingFormDto dto) {
        User exporter = getUserOrThrow(exporterId);

        Container container = containerRepository.findByIdAndActiveTrue(containerId)
                .filter(c -> !c.getDepartureDate().isBefore(LocalDate.now()))
                .orElseThrow(() -> new ResourceNotFoundException("Container not found."));

        BigDecimal requestedCbm = dto.getRequestedCbm();
        if (requestedCbm == null || requestedCbm.compareTo(BigDecimal.ZERO) <= 0
                || requestedCbm.compareTo(container.getAvailableCapacityCbm()) > 0) {
            throw new BusinessRuleException(
                    "Only " + container.getAvailableCapacityCbm().toPlainString()
                            + " CBM available. Please request less."
            );
        }

        if (bookingRepository.existsByContainerAndExporterAndStatusIn(container, exporter, OPEN_STATUSES)) {
            throw new BusinessRuleException(
                    "You already have an open booking (PENDING or CONFIRMED) on this container."
            );
        }

        // Snapshot totalPrice on the booking so later price edits by the provider never alter existing bookings.
        BigDecimal totalPrice = requestedCbm
                .multiply(container.getPricePerCbm())
                .setScale(2, RoundingMode.HALF_UP);

        container.setAvailableCapacityCbm(container.getAvailableCapacityCbm().subtract(requestedCbm));
        containerRepository.save(container);

        Booking booking = Booking.builder()
                .container(container)
                .exporter(exporter)
                .requestedCbm(requestedCbm)
                .totalPrice(totalPrice)
                .status(BookingStatus.PENDING)
                .build();

        return bookingRepository.save(booking).getId();
    }

    @Transactional(readOnly = true)
    public List<BookingViewDto> getBookingsForExporter(Long exporterId) {
        User exporter = getUserOrThrow(exporterId);
        return bookingRepository.findByExporterOrderByCreatedAtDesc(exporter)
                .stream()
                .map(this::toExporterViewDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BookingViewDto> getBookingsForProvider(Long providerId) {
        User provider = getUserOrThrow(providerId);
        return bookingRepository.findByContainerProviderOrderByCreatedAtDesc(provider)
                .stream()
                .map(this::toProviderViewDto)
                .toList();
    }

    @Transactional
    public void confirmBooking(Long providerId, Long bookingId) {
        User provider = getUserOrThrow(providerId);
        Booking booking = bookingRepository.findByIdAndContainerProvider(bookingId, provider)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found."));

        validateTransition(booking.getStatus(), BookingStatus.CONFIRMED);
        booking.setStatus(BookingStatus.CONFIRMED);
        bookingRepository.save(booking);
    }

    @Transactional
    public void rejectBooking(Long providerId, Long bookingId) {
        User provider = getUserOrThrow(providerId);
        Booking booking = bookingRepository.findByIdAndContainerProvider(bookingId, provider)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found."));

        validateTransition(booking.getStatus(), BookingStatus.REJECTED);
        restoreCapacity(booking.getContainer(), booking.getRequestedCbm());
        booking.setStatus(BookingStatus.REJECTED);
        bookingRepository.save(booking);
    }

    @Transactional
    public void cancelBooking(Long exporterId, Long bookingId) {
        User exporter = getUserOrThrow(exporterId);
        Booking booking = bookingRepository.findByIdAndExporter(bookingId, exporter)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found."));

        validateTransition(booking.getStatus(), BookingStatus.CANCELLED);

        if (booking.getStatus() == BookingStatus.CONFIRMED
                && booking.getContainer().getDepartureDate().isBefore(LocalDate.now())) {
            throw new BusinessRuleException("Confirmed bookings cannot be cancelled after departure.");
        }

        restoreCapacity(booking.getContainer(), booking.getRequestedCbm());
        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);
    }

    // Single source of truth for allowed BookingStatus transitions.
    // REJECTED and CANCELLED are terminal states.
    private void validateTransition(BookingStatus current, BookingStatus target) {
        boolean allowed = switch (current) {
            case PENDING -> target == BookingStatus.CONFIRMED
                    || target == BookingStatus.REJECTED
                    || target == BookingStatus.CANCELLED;
            case CONFIRMED -> target == BookingStatus.CANCELLED;
            case REJECTED, CANCELLED -> false;
        };

        if (!allowed) {
            throw new BusinessRuleException(
                    "Cannot change booking status from " + current + " to " + target + "."
            );
        }
    }

    private void restoreCapacity(Container container, BigDecimal releasedCbm) {
        BigDecimal restored = container.getAvailableCapacityCbm().add(releasedCbm);
        // Safety cap: restored available capacity must never exceed total capacity.
        if (restored.compareTo(container.getTotalCapacityCbm()) > 0) {
            restored = container.getTotalCapacityCbm();
        }
        container.setAvailableCapacityCbm(restored);
        containerRepository.save(container);
    }

    private User getUserOrThrow(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
    }

    private BookingViewDto toExporterViewDto(Booking booking) {
        Container container = booking.getContainer();
        User provider = container.getProvider();
        boolean notDeparted = !container.getDepartureDate().isBefore(LocalDate.now());
        boolean canCancel = booking.getStatus() == BookingStatus.PENDING
                || (booking.getStatus() == BookingStatus.CONFIRMED && notDeparted);

        return BookingViewDto.builder()
                .id(booking.getId())
                .containerId(container.getId())
                .origin(container.getOrigin())
                .destination(container.getDestination())
                .departureDate(container.getDepartureDate())
                .containerType(container.getContainerType())
                .requestedCbm(booking.getRequestedCbm())
                .totalPrice(booking.getTotalPrice())
                .status(booking.getStatus())
                .createdAt(booking.getCreatedAt())
                .counterpartyName(provider.getName())
                .counterpartyCompany(resolveCompany(provider))
                .canCancel(canCancel)
                .canConfirm(false)
                .canReject(false)
                .build();
    }

    private BookingViewDto toProviderViewDto(Booking booking) {
        Container container = booking.getContainer();
        User exporter = booking.getExporter();
        boolean isPending = booking.getStatus() == BookingStatus.PENDING;

        return BookingViewDto.builder()
                .id(booking.getId())
                .containerId(container.getId())
                .origin(container.getOrigin())
                .destination(container.getDestination())
                .departureDate(container.getDepartureDate())
                .containerType(container.getContainerType())
                .requestedCbm(booking.getRequestedCbm())
                .totalPrice(booking.getTotalPrice())
                .status(booking.getStatus())
                .createdAt(booking.getCreatedAt())
                .counterpartyName(exporter.getName())
                .counterpartyCompany(resolveCompany(exporter))
                .exporterEmail(exporter.getEmail())
                .canCancel(false)
                .canConfirm(isPending)
                .canReject(isPending)
                .build();
    }

    private String resolveCompany(User user) {
        return (user.getCompanyName() != null && !user.getCompanyName().isBlank())
                ? user.getCompanyName()
                : user.getName();
    }
}
