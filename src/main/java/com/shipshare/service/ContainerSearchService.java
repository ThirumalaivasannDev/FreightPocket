package com.shipshare.service;

import com.shipshare.dto.ContainerDetailsDto;
import com.shipshare.dto.ContainerSearchDto;
import com.shipshare.dto.ContainerSearchResultDto;
import com.shipshare.entity.Container;
import com.shipshare.entity.User;
import com.shipshare.exception.ResourceNotFoundException;
import com.shipshare.repository.ContainerRepository;
import com.shipshare.specification.ContainerSpecifications;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ContainerSearchService {

    public static final int PAGE_SIZE = 5;

    // Whitelist prevents clients from injecting arbitrary entity field names (e.g. "provider.password") into ORDER BY.
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "departureDate",
            "pricePerCbm",
            "availableCapacityCbm"
    );

    private final ContainerRepository containerRepository;

    @Transactional(readOnly = true)
    public Page<ContainerSearchResultDto> searchContainers(ContainerSearchDto criteria) {
        LocalDate today = LocalDate.now();
        LocalDate effectiveDepartureFrom = (criteria.getDepartureFrom() != null
                && criteria.getDepartureFrom().isAfter(today))
                ? criteria.getDepartureFrom()
                : today;

        Specification<Container> spec = Specification
                .where(ContainerSpecifications.isActive())
                .and(ContainerSpecifications.departsOnOrAfter(effectiveDepartureFrom))
                .and(ContainerSpecifications.hasAvailableCapacity())
                .and(ContainerSpecifications.originContains(criteria.getOrigin()))
                .and(ContainerSpecifications.destinationContains(criteria.getDestination()))
                .and(ContainerSpecifications.hasAtLeastCbm(criteria.getRequiredCbm()));

        String safeSortBy = resolveSortField(criteria.getSortBy());
        Sort.Direction safeDirection = "desc".equalsIgnoreCase(criteria.getDirection())
                ? Sort.Direction.DESC
                : Sort.Direction.ASC;
        int safePage = Math.max(criteria.getPage(), 0);

        Pageable pageable = PageRequest.of(safePage, PAGE_SIZE, Sort.by(safeDirection, safeSortBy));

        return containerRepository.findAll(spec, pageable)
                .map(this::toResultDto);
    }

    @Transactional(readOnly = true)
    public ContainerDetailsDto getContainerDetails(Long id) {
        Container container = containerRepository.findByIdAndActiveTrue(id)
                .filter(c -> !c.getDepartureDate().isBefore(LocalDate.now()))
                .orElseThrow(() -> new ResourceNotFoundException("Container not found."));

        return toDetailsDto(container);
    }

    public String resolveSortField(String requestedSort) {
        if (requestedSort != null && ALLOWED_SORT_FIELDS.contains(requestedSort)) {
            return requestedSort;
        }
        return "departureDate";
    }

    public String resolveDirection(String requestedDirection) {
        return "desc".equalsIgnoreCase(requestedDirection) ? "desc" : "asc";
    }

    private String resolveProviderCompanyName(User provider) {
        String company = provider.getCompanyName();
        return (company != null && !company.isBlank()) ? company : provider.getName();
    }

    private ContainerSearchResultDto toResultDto(Container container) {
        return ContainerSearchResultDto.builder()
                .id(container.getId())
                .origin(container.getOrigin())
                .destination(container.getDestination())
                .departureDate(container.getDepartureDate())
                .containerType(container.getContainerType())
                .availableCapacityCbm(container.getAvailableCapacityCbm())
                .pricePerCbm(container.getPricePerCbm())
                .providerCompanyName(resolveProviderCompanyName(container.getProvider()))
                .build();
    }

    private ContainerDetailsDto toDetailsDto(Container container) {
        User provider = container.getProvider();
        return ContainerDetailsDto.builder()
                .id(container.getId())
                .origin(container.getOrigin())
                .destination(container.getDestination())
                .departureDate(container.getDepartureDate())
                .containerType(container.getContainerType())
                .totalCapacityCbm(container.getTotalCapacityCbm())
                .availableCapacityCbm(container.getAvailableCapacityCbm())
                .pricePerCbm(container.getPricePerCbm())
                .providerCompanyName(resolveProviderCompanyName(provider))
                .providerName(provider.getName())
                .build();
    }
}
