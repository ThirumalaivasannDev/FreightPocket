package com.shipshare.service;

import com.shipshare.dto.ContainerSearchDto;
import com.shipshare.dto.ContainerSearchResultDto;
import com.shipshare.entity.Container;
import com.shipshare.exception.ResourceNotFoundException;
import com.shipshare.repository.ContainerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContainerSearchServiceTest {

    @Mock
    private ContainerRepository containerRepository;

    @InjectMocks
    private ContainerSearchService containerSearchService;

    @Test
    @SuppressWarnings("unchecked")
    void invalidSortByShouldFallBackToDepartureDate() {
        ContainerSearchDto criteria = new ContainerSearchDto();
        criteria.setSortBy("provider.password");
        criteria.setDirection("sideways");

        when(containerRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(Page.empty());

        Page<ContainerSearchResultDto> result = containerSearchService.searchContainers(criteria);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(containerRepository).findAll(any(Specification.class), captor.capture());

        Pageable used = captor.getValue();
        Sort.Order order = used.getSort().getOrderFor("departureDate");
        assertThat(order).isNotNull();
        assertThat(order.getDirection()).isEqualTo(Sort.Direction.ASC);
        assertThat(used.getPageSize()).isEqualTo(ContainerSearchService.PAGE_SIZE);
        assertThat(result).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void negativePageShouldBeClampedToZero() {
        ContainerSearchDto criteria = new ContainerSearchDto();
        criteria.setPage(-5);

        when(containerRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(Page.empty());

        containerSearchService.searchContainers(criteria);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(containerRepository).findAll(any(Specification.class), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isZero();
    }

    @Test
    void detailsForUnknownOrInactiveContainerShouldThrowResourceNotFoundException() {
        when(containerRepository.findByIdAndActiveTrue(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> containerSearchService.getContainerDetails(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void detailsForPastContainerShouldThrowResourceNotFoundException() {
        Container past = Container.builder()
                .id(42L)
                .departureDate(LocalDate.now().minusDays(2))
                .active(true)
                .build();
        when(containerRepository.findByIdAndActiveTrue(42L)).thenReturn(Optional.of(past));

        assertThatThrownBy(() -> containerSearchService.getContainerDetails(42L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
