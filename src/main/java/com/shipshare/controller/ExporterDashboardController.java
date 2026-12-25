package com.shipshare.controller;

import com.shipshare.security.CustomUserDetails;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ExporterDashboardController {

    @GetMapping("/exporter/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        String displayName = (authentication.getPrincipal() instanceof CustomUserDetails user)
                ? user.getName()
                : authentication.getName();
        model.addAttribute("userName", displayName);
        return "exporter/dashboard";
    }
}
