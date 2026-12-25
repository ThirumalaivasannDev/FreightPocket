package com.shipshare.security;

import com.shipshare.controller.ExporterContainerController;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ExporterContainerController.class)
@Import(SecurityConfig.class)
class ExporterContainerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ContainerSearchService containerSearchService;

    @Test
    @WithMockUser(roles = "PROVIDER")
    void providerShouldReceiveForbiddenOnExporterContainers() throws Exception {
        mockMvc.perform(get("/exporter/containers"))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/access-denied"));
    }

    @Test
    void unauthenticatedUserShouldBeRedirectedToLoginOnExporterContainers() throws Exception {
        mockMvc.perform(get("/exporter/containers"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }
}
