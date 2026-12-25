package com.shipshare.controller;

import com.shipshare.dto.ContainerFormDto;
import com.shipshare.exception.BusinessRuleException;
import com.shipshare.security.CustomUserDetails;
import com.shipshare.service.ContainerService;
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
@RequestMapping("/provider/containers")
@RequiredArgsConstructor
public class ProviderContainerController {

    private final ContainerService containerService;

    @GetMapping
    public String listContainers(@AuthenticationPrincipal CustomUserDetails currentUser, Model model) {
        model.addAttribute("containers", containerService.getContainersForProvider(currentUser.getId()));
        return "provider/containers/list";
    }

    @GetMapping("/new")
    public String showCreateForm(Model model) {
        model.addAttribute("containerForm", new ContainerFormDto());
        model.addAttribute("isEdit", false);
        return "provider/containers/form";
    }

    @PostMapping
    public String createContainer(@AuthenticationPrincipal CustomUserDetails currentUser,
                                  @Valid @ModelAttribute("containerForm") ContainerFormDto formDto,
                                  BindingResult bindingResult,
                                  Model model,
                                  RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("isEdit", false);
            return "provider/containers/form";
        }

        containerService.createContainer(currentUser.getId(), formDto);
        redirectAttributes.addFlashAttribute("successMessage", "Container added.");
        return "redirect:/provider/containers";
    }

    @GetMapping("/{id}/edit")
    public String showEditForm(@AuthenticationPrincipal CustomUserDetails currentUser,
                               @PathVariable Long id,
                               Model model) {
        ContainerFormDto formDto = containerService.getContainerForEdit(currentUser.getId(), id);
        model.addAttribute("containerForm", formDto);
        model.addAttribute("containerId", id);
        model.addAttribute("availableCapacityCbm", containerService.getAvailableCapacity(currentUser.getId(), id));
        model.addAttribute("isEdit", true);
        return "provider/containers/form";
    }

    @PostMapping("/{id}")
    public String updateContainer(@AuthenticationPrincipal CustomUserDetails currentUser,
                                  @PathVariable Long id,
                                  @Valid @ModelAttribute("containerForm") ContainerFormDto formDto,
                                  BindingResult bindingResult,
                                  Model model,
                                  RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            prepareEditModel(model, currentUser.getId(), id);
            return "provider/containers/form";
        }

        try {
            containerService.updateContainer(currentUser.getId(), id, formDto);
        } catch (BusinessRuleException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            prepareEditModel(model, currentUser.getId(), id);
            return "provider/containers/form";
        } catch (ObjectOptimisticLockingFailureException ex) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "This container was just updated by someone else. Please review the latest details and try again."
            );
            return "redirect:/provider/containers/" + id + "/edit";
        }

        redirectAttributes.addFlashAttribute("successMessage", "Container updated.");
        return "redirect:/provider/containers";
    }

    @PostMapping("/{id}/delete")
    public String deleteContainer(@AuthenticationPrincipal CustomUserDetails currentUser,
                                  @PathVariable Long id,
                                  RedirectAttributes redirectAttributes) {
        try {
            containerService.deleteContainer(currentUser.getId(), id);
            redirectAttributes.addFlashAttribute("successMessage", "Container deleted.");
        } catch (BusinessRuleException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/provider/containers";
    }

    private void prepareEditModel(Model model, Long providerId, Long containerId) {
        model.addAttribute("containerId", containerId);
        model.addAttribute("availableCapacityCbm", containerService.getAvailableCapacity(providerId, containerId));
        model.addAttribute("isEdit", true);
    }
}
