package com.invoicesystem.controller;

import com.invoicesystem.dto.InvoiceDto;
import com.invoicesystem.model.Invoice;
import com.invoicesystem.model.Invoice.InvoiceStatus;
import com.invoicesystem.service.InvoiceService;
import com.invoicesystem.service.PdfGenerationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.invoicesystem.service.ClientService;

@Controller
@RequestMapping("/invoices")
@RequiredArgsConstructor
public class InvoiceController {

    private final InvoiceService invoiceService;
    private final PdfGenerationService pdfGenerationService;
    private final ClientService clientService;

    @GetMapping
    public String listInvoices(
            @RequestParam(required = false) InvoiceStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserDetails userDetails,
            Model model) {

        PageRequest pageRequest = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<Invoice> invoices;

        if (search != null && !search.isBlank()) {
            invoices = invoiceService.searchInvoices(userDetails.getUsername(), search, pageRequest);
        } else {
            invoices = invoiceService.getInvoicesByUser(userDetails.getUsername(), status, pageRequest);
        }

        InvoiceDto.DashboardStats stats = invoiceService.getDashboardStats(userDetails.getUsername());

        model.addAttribute("invoices", invoices);
        model.addAttribute("stats", stats);
        model.addAttribute("currentStatus", status);
        model.addAttribute("search", search);
        model.addAttribute("statuses", InvoiceStatus.values());
        return "invoice/list";
    }

    @GetMapping("/new")
    public String showCreateForm(Model model) {
        model.addAttribute("request", new InvoiceDto.Request());
        model.addAttribute("clients", clientService.getActiveClients(
                org.springframework.data.domain.PageRequest.of(0, 200)).getContent());
        return "invoice/create";
    }

    @PostMapping("/new")
    public String createInvoice(
            @Valid @ModelAttribute("request") InvoiceDto.Request request,
            BindingResult bindingResult,
            @AuthenticationPrincipal UserDetails userDetails,
            RedirectAttributes redirectAttributes,
            Model model) {

        if (bindingResult.hasErrors()) {
            return "invoice/create";
        }

        try {
            Invoice invoice = invoiceService.createInvoice(request, userDetails.getUsername());
            redirectAttributes.addFlashAttribute("success",
                    "Invoice " + invoice.getInvoiceNumber() + " created successfully!");
            return "redirect:/invoices/" + invoice.getId();
        } catch (Exception e) {
            model.addAttribute("error", e.getMessage());
            return "invoice/create";
        }
    }

    @GetMapping("/{id}")
    public String viewInvoice(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails,
            Model model) {

        Invoice invoice = invoiceService.getInvoiceForUser(id, userDetails.getUsername());
        model.addAttribute("invoice", invoice);
        return "invoice/view";
    }

    @PostMapping("/{id}/send")
    public String sendInvoice(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails,
            RedirectAttributes redirectAttributes) {

        try {
            Invoice invoice = invoiceService.sendInvoice(id, userDetails.getUsername());
            redirectAttributes.addFlashAttribute("success",
                    "Invoice " + invoice.getInvoiceNumber() + " sent to " + invoice.getClient().getEmail());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Failed to send invoice: " + e.getMessage());
        }
        return "redirect:/invoices/" + id;
    }

    @PostMapping("/{id}/pay")
    public String markAsPaid(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails,
            RedirectAttributes redirectAttributes) {

        try {
            Invoice invoice = invoiceService.markAsPaid(id, userDetails.getUsername());
            redirectAttributes.addFlashAttribute("success",
                    "Invoice " + invoice.getInvoiceNumber() + " marked as paid!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/invoices/" + id;
    }

    @PostMapping("/{id}/cancel")
    public String cancelInvoice(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails,
            RedirectAttributes redirectAttributes) {

        try {
            invoiceService.cancelInvoice(id, userDetails.getUsername());
            redirectAttributes.addFlashAttribute("success", "Invoice cancelled.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/invoices/" + id;
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> downloadPdf(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {

        Invoice invoice = invoiceService.getInvoiceForUser(id, userDetails.getUsername());
        byte[] pdfBytes = pdfGenerationService.generateInvoicePdfBytes(invoice);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + invoice.getInvoiceNumber() + ".pdf\"")
                .body(pdfBytes);
    }

    @GetMapping("/dashboard")
    public String dashboard(
            @AuthenticationPrincipal UserDetails userDetails,
            Model model) {

        InvoiceDto.DashboardStats stats = invoiceService.getDashboardStats(userDetails.getUsername());
        Page<Invoice> recentInvoices = invoiceService.getInvoicesByUser(
                userDetails.getUsername(), null, PageRequest.of(0, 5, Sort.by("createdAt").descending()));

        model.addAttribute("stats", stats);
        model.addAttribute("recentInvoices", recentInvoices.getContent());
        return "invoice/dashboard";
    }
}
