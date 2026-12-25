package com.shipshare.security;

import com.shipshare.controller.ExporterBookingController;
import com.shipshare.controller.ProviderBookingController;
import com.shipshare.service.BookingService;
import com.shipshare.service.ContainerSearchService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        ExporterBookingController.class,
        ProviderBookingController.class
})
@Import(SecurityConfig.class)
class BookingSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookingService bookingService;

    @MockitoBean
    private ContainerSearchService containerSearchService;

    @Test
    @WithMockUser(roles = "PROVIDER")
    void providerShouldReceiveForbiddenOnExporterBookings() throws Exception {
        mockMvc.perform(get("/exporter/bookings"))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/access-denied"));
    }

    @Test
    @WithMockUser(roles = "EXPORTER")
    void exporterShouldReceiveForbiddenOnProviderBookings() throws Exception {
        mockMvc.perform(get("/provider/bookings"))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/access-denied"));
    }
}
