package com.shipshare.controller;

import com.shipshare.exception.BusinessRuleException;
import com.shipshare.security.CustomUserDetails;
import com.shipshare.service.BookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/provider")
@RequiredArgsConstructor
public class ProviderBookingController {

    private static final String OPTIMISTIC_LOCK_MESSAGE =
            "This container was just updated by someone else. Please review the latest details and try again.";

    private final BookingService bookingService;

    @GetMapping("/bookings")
    public String listBookings(@AuthenticationPrincipal CustomUserDetails currentUser, Model model) {
        model.addAttribute("bookings", bookingService.getBookingsForProvider(currentUser.getId()));
        return "provider/bookings/list";
    }

    @PostMapping("/bookings/{id}/confirm")
    public String confirmBooking(@AuthenticationPrincipal CustomUserDetails currentUser,
                                 @PathVariable Long id,
                                 RedirectAttributes redirectAttributes) {
        try {
            bookingService.confirmBooking(currentUser.getId(), id);
            redirectAttributes.addFlashAttribute("successMessage", "Booking confirmed.");
        } catch (BusinessRuleException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (ObjectOptimisticLockingFailureException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", OPTIMISTIC_LOCK_MESSAGE);
        }
        return "redirect:/provider/bookings";
    }

    @PostMapping("/bookings/{id}/reject")
    public String rejectBooking(@AuthenticationPrincipal CustomUserDetails currentUser,
                                @PathVariable Long id,
                                RedirectAttributes redirectAttributes) {
        try {
            bookingService.rejectBooking(currentUser.getId(), id);
            redirectAttributes.addFlashAttribute("successMessage", "Booking rejected and space restored.");
        } catch (BusinessRuleException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (ObjectOptimisticLockingFailureException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", OPTIMISTIC_LOCK_MESSAGE);
        }
        return "redirect:/provider/bookings";
    }
}
