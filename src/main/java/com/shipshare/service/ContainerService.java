package com.shipshare.service;

import com.shipshare.dto.ContainerFormDto;
import com.shipshare.dto.ContainerViewDto;
import com.shipshare.entity.Container;
import com.shipshare.entity.User;
import com.shipshare.exception.BusinessRuleException;
import com.shipshare.exception.ResourceNotFoundException;
import com.shipshare.repository.BookingRepository;
import com.shipshare.repository.ContainerRepository;
import com.shipshare.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ContainerService {

    private final ContainerRepository containerRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;

    @Transactional
    public ContainerViewDto createContainer(Long providerId, ContainerFormDto dto) {
        User provider = getProviderOrThrow(providerId);

        Container container = Container.builder()
                .provider(provider)
                .origin(dto.getOrigin().trim())
                .destination(dto.getDestination().trim())
                .departureDate(dto.getDepartureDate())
                .containerType(dto.getContainerType())
                .totalCapacityCbm(dto.getTotalCapacityCbm())
                .availableCapacityCbm(dto.getTotalCapacityCbm())
                .pricePerCbm(dto.getPricePerCbm())
                .active(true)
                .build();

        return toViewDto(containerRepository.save(container));
    }

    @Transactional(readOnly = true)
    public List<ContainerViewDto> getContainersForProvider(Long providerId) {
        User provider = getProviderOrThrow(providerId);
        return containerRepository.findByProviderOrderByDepartureDateAsc(provider)
                .stream()
                .map(this::toViewDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public ContainerFormDto getContainerForEdit(Long providerId, Long containerId) {
        Container container = findOwnedContainerOrThrow(providerId, containerId);
        return toFormDto(container);
    }

    @Transactional(readOnly = true)
    public BigDecimal getAvailableCapacity(Long providerId, Long containerId) {
        return findOwnedContainerOrThrow(providerId, containerId).getAvailableCapacityCbm();
    }

    @Transactional
    public ContainerViewDto updateContainer(Long providerId, Long containerId, ContainerFormDto dto) {
        Container container = findOwnedContainerOrThrow(providerId, containerId);

        // Preserve already-booked CBM when total capacity changes:
        // booked = oldTotal - oldAvailable; newTotal cannot drop below booked.
        BigDecimal bookedCapacity = container.getTotalCapacityCbm()
                .subtract(container.getAvailableCapacityCbm());
        BigDecimal newTotalCapacity = dto.getTotalCapacityCbm();

        if (newTotalCapacity.compareTo(bookedCapacity) < 0) {
            throw new BusinessRuleException(
                    "Total capacity cannot be less than the already booked capacity ("
                            + bookedCapacity.toPlainString() + " CBM)."
            );
        }

        BigDecimal newAvailableCapacity = newTotalCapacity.subtract(bookedCapacity);

        container.setOrigin(dto.getOrigin().trim());
        container.setDestination(dto.getDestination().trim());
        container.setDepartureDate(dto.getDepartureDate());
        container.setContainerType(dto.getContainerType());
        container.setTotalCapacityCbm(newTotalCapacity);
        container.setAvailableCapacityCbm(newAvailableCapacity);
        container.setPricePerCbm(dto.getPricePerCbm());
        container.setActive(dto.isActive());

        return toViewDto(containerRepository.save(container));
    }

    @Transactional
    public void deleteContainer(Long providerId, Long containerId) {
        Container container = findOwnedContainerOrThrow(providerId, containerId);

        if (bookingRepository.existsByContainer(container)) {
            throw new BusinessRuleException(
                    "This container has bookings and cannot be deleted. Mark it inactive instead."
            );
        }

        containerRepository.delete(container);
    }

    private User getProviderOrThrow(Long providerId) {
        return userRepository.findById(providerId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider account not found."));
    }

    // Returning 404 for both "missing" and "owned by another provider" avoids leaking container IDs.
    private Container findOwnedContainerOrThrow(Long providerId, Long containerId) {
        User provider = getProviderOrThrow(providerId);
        return containerRepository.findByIdAndProvider(containerId, provider)
                .orElseThrow(() -> new ResourceNotFoundException("Container not found."));
    }

    private ContainerViewDto toViewDto(Container container) {
        return ContainerViewDto.builder()
                .id(container.getId())
                .origin(container.getOrigin())
                .destination(container.getDestination())
                .departureDate(container.getDepartureDate())
                .containerType(container.getContainerType())
                .totalCapacityCbm(container.getTotalCapacityCbm())
                .availableCapacityCbm(container.getAvailableCapacityCbm())
                .pricePerCbm(container.getPricePerCbm())
                .active(container.isActive())
                .build();
    }

    private ContainerFormDto toFormDto(Container container) {
        ContainerFormDto dto = new ContainerFormDto();
        dto.setOrigin(container.getOrigin());
        dto.setDestination(container.getDestination());
        dto.setDepartureDate(container.getDepartureDate());
        dto.setContainerType(container.getContainerType());
        dto.setTotalCapacityCbm(container.getTotalCapacityCbm());
        dto.setPricePerCbm(container.getPricePerCbm());
        dto.setActive(container.isActive());
        return dto;
    }
}
