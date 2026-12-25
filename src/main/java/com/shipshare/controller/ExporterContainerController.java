package com.shipshare.controller;

import com.shipshare.dto.BookingFormDto;
import com.shipshare.dto.ContainerDetailsDto;
import com.shipshare.dto.ContainerSearchDto;
import com.shipshare.dto.ContainerSearchResultDto;
import com.shipshare.service.ContainerSearchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.LinkedHashMap;
import java.util.Map;

@Controller
@RequestMapping("/exporter/containers")
@RequiredArgsConstructor
public class ExporterContainerController {

    private final ContainerSearchService containerSearchService;

    @GetMapping
    public String searchContainers(@Valid @ModelAttribute("criteria") ContainerSearchDto criteria,
                                   BindingResult bindingResult,
                                   Model model) {
        // Normalize sort/direction/page for form state and pagination links even if tampered in URL.
        criteria.setSortBy(containerSearchService.resolveSortField(criteria.getSortBy()));
        criteria.setDirection(containerSearchService.resolveDirection(criteria.getDirection()));
        criteria.setPage(Math.max(criteria.getPage(), 0));

        model.addAttribute("sortOptions", buildSortOptions());

        if (bindingResult.hasErrors()) {
            model.addAttribute("results", null);
            return "exporter/containers/search";
        }

        Page<ContainerSearchResultDto> results = containerSearchService.searchContainers(criteria);
        model.addAttribute("results", results);

        int currentPage = results.getNumber();
        int totalPages = results.getTotalPages();
        int startPage = Math.max(0, currentPage - 2);
        int endPage = totalPages == 0 ? 0 : Math.min(totalPages - 1, currentPage + 2);
        model.addAttribute("startPage", startPage);
        model.addAttribute("endPage", endPage);

        return "exporter/containers/search";
    }

    @GetMapping("/{id}")
    public String containerDetails(@PathVariable Long id, Model model) {
        ContainerDetailsDto container = containerSearchService.getContainerDetails(id);
        model.addAttribute("container", container);
        model.addAttribute("bookingForm", new BookingFormDto());
        model.addAttribute("bookedPercent", calculateBookedPercent(container));
        return "exporter/containers/details";
    }

    static long calculateBookedPercent(ContainerDetailsDto container) {
        if (container.getTotalCapacityCbm() == null
                || container.getTotalCapacityCbm().signum() <= 0) {
            return 0L;
        }
        double bookedPercent = container.getTotalCapacityCbm()
                .subtract(container.getAvailableCapacityCbm())
                .doubleValue() * 100.0 / container.getTotalCapacityCbm().doubleValue();
        return Math.round(Math.max(0.0, Math.min(100.0, bookedPercent)));
    }

    private Map<String, String> buildSortOptions() {
        Map<String, String> options = new LinkedHashMap<>();
        options.put("departureDate", "Departure Date");
        options.put("pricePerCbm", "Price per CBM");
        options.put("availableCapacityCbm", "Available Capacity");
        return options;
    }
}
