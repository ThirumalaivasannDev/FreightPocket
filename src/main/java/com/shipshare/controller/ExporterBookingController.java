package com.shipshare.controller;

import com.shipshare.dto.BookingFormDto;
import com.shipshare.dto.ContainerDetailsDto;
import com.shipshare.exception.BusinessRuleException;
import com.shipshare.security.CustomUserDetails;
import com.shipshare.service.BookingService;
import com.shipshare.service.ContainerSearchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/exporter")
@RequiredArgsConstructor
public class ExporterBookingController {

    private static final String OPTIMISTIC_LOCK_MESSAGE =
            "This container was just updated by someone else. Please review the latest details and try again.";

    private final BookingService bookingService;
    private final ContainerSearchService containerSearchService;

    @PostMapping("/containers/{id}/book")
    public String createBooking(@AuthenticationPrincipal CustomUserDetails currentUser,
                                @PathVariable Long id,
                                @Valid @ModelAttribute("bookingForm") BookingFormDto bookingForm,
                                BindingResult bindingResult,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            populateContainerDetails(model, id);
            return "exporter/containers/details";
        }

        try {
            bookingService.createBooking(currentUser.getId(), id, bookingForm);
        } catch (BusinessRuleException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            populateContainerDetails(model, id);
            return "exporter/containers/details";
        } catch (ObjectOptimisticLockingFailureException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", OPTIMISTIC_LOCK_MESSAGE);
            return "redirect:/exporter/containers/" + id;
        }

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Booking request sent. Waiting for provider confirmation."
        );
        return "redirect:/exporter/bookings";
    }

    @GetMapping("/bookings")
    public String listBookings(@AuthenticationPrincipal CustomUserDetails currentUser, Model model) {
        model.addAttribute("bookings", bookingService.getBookingsForExporter(currentUser.getId()));
        return "exporter/bookings/list";
    }

    @PostMapping("/bookings/{id}/cancel")
    public String cancelBooking(@AuthenticationPrincipal CustomUserDetails currentUser,
                                @PathVariable Long id,
                                RedirectAttributes redirectAttributes) {
        try {
            bookingService.cancelBooking(currentUser.getId(), id);
            redirectAttributes.addFlashAttribute("successMessage", "Booking cancelled and space released.");
        } catch (BusinessRuleException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (ObjectOptimisticLockingFailureException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", OPTIMISTIC_LOCK_MESSAGE);
        }
        return "redirect:/exporter/bookings";
    }

    private void populateContainerDetails(Model model, Long containerId) {
        ContainerDetailsDto container = containerSearchService.getContainerDetails(containerId);
        model.addAttribute("container", container);
        model.addAttribute("bookedPercent", ExporterContainerController.calculateBookedPercent(container));
    }
}
