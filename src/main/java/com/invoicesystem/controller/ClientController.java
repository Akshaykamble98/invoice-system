package com.invoicesystem.controller;

import com.invoicesystem.dto.ClientDto;
import com.invoicesystem.model.Client;
import com.invoicesystem.service.ClientService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/clients")
@RequiredArgsConstructor
public class ClientController {

    private final ClientService clientService;

    @GetMapping
    public String listClients(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Model model) {

        PageRequest pageRequest = PageRequest.of(page, size, Sort.by("name").ascending());
        Page<Client> clients;

        if (search != null && !search.isBlank()) {
            clients = clientService.searchClients(search, pageRequest);
        } else {
            clients = clientService.getActiveClients(pageRequest);
        }

        model.addAttribute("clients", clients);
        model.addAttribute("search", search);
        return "client/list";
    }

    @GetMapping("/new")
    public String showCreateForm(Model model) {
        model.addAttribute("request", new ClientDto.Request());
        return "client/create";
    }

    @PostMapping("/new")
    public String createClient(
            @Valid @ModelAttribute("request") ClientDto.Request request,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes,
            Model model) {

        if (bindingResult.hasErrors()) {
            return "client/create";
        }

        try {
            Client client = clientService.createClient(request);
            redirectAttributes.addFlashAttribute("success",
                    "Client " + client.getName() + " created successfully!");
            return "redirect:/clients/" + client.getId();
        } catch (Exception e) {
            model.addAttribute("error", e.getMessage());
            return "client/create";
        }
    }

    @GetMapping("/{id}")
    public String viewClient(@PathVariable Long id, Model model) {
        Client client = clientService.getClientById(id);
        model.addAttribute("client", client);
        return "client/view";
    }

    @GetMapping("/{id}/edit")
    public String showEditForm(@PathVariable Long id, Model model) {
        Client client = clientService.getClientById(id);
        ClientDto.Request request = ClientDto.Request.builder()
                .name(client.getName())
                .email(client.getEmail())
                .phone(client.getPhone())
                .companyName(client.getCompanyName())
                .taxNumber(client.getTaxNumber())
                .address(client.getAddress())
                .city(client.getCity())
                .country(client.getCountry())
                .postalCode(client.getPostalCode())
                .paymentTermsDays(client.getPaymentTermsDays())
                .build();
        model.addAttribute("client", client);
        model.addAttribute("request", request);
        return "client/edit";
    }

    @PostMapping("/{id}/edit")
    public String updateClient(
            @PathVariable Long id,
            @Valid @ModelAttribute("request") ClientDto.Request request,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes,
            Model model) {

        if (bindingResult.hasErrors()) {
            model.addAttribute("client", clientService.getClientById(id));
            return "client/edit";
        }

        try {
            clientService.updateClient(id, request);
            redirectAttributes.addFlashAttribute("success", "Client updated successfully!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/clients/" + id;
    }

    @PostMapping("/{id}/deactivate")
    public String deactivateClient(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            clientService.deactivateClient(id);
            redirectAttributes.addFlashAttribute("success", "Client deactivated.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/clients";
    }
}
