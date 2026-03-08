package com.invoicesystem.service;

import com.invoicesystem.dto.InvoiceDto;
import com.invoicesystem.model.Client;
import com.invoicesystem.model.Invoice;
import com.invoicesystem.model.User;
import com.invoicesystem.repository.ClientRepository;
import com.invoicesystem.repository.InvoiceRepository;
import com.invoicesystem.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceTest {

    @Mock private InvoiceRepository invoiceRepository;
    @Mock private ClientRepository clientRepository;
    @Mock private UserRepository userRepository;
    @Mock private PdfGenerationService pdfGenerationService;
    @Mock private EmailService emailService;

    @InjectMocks
    private InvoiceService invoiceService;

    private User testUser;
    private Client testClient;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L).username("testuser").email("test@test.com")
                .password("pass").fullName("Test User")
                .roles(Set.of("USER")).build();

        testClient = Client.builder()
                .id(1L).name("Test Client").email("client@test.com")
                .paymentTermsDays(30).build();
    }

    @Test
    @DisplayName("Should create invoice with correct totals")
    void shouldCreateInvoice() {
        // Given
        InvoiceDto.Request request = InvoiceDto.Request.builder()
                .clientId(1L)
                .issueDate(LocalDate.now())
                .dueDate(LocalDate.now().plusDays(30))
                .taxRate(BigDecimal.valueOf(10))
                .discountAmount(BigDecimal.ZERO)
                .currency("USD")
                .items(List.of(
                        new InvoiceDto.ItemRequest("Service A", BigDecimal.valueOf(2), BigDecimal.valueOf(100)),
                        new InvoiceDto.ItemRequest("Service B", BigDecimal.ONE, BigDecimal.valueOf(50))
                ))
                .build();

        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(clientRepository.findById(1L)).thenReturn(Optional.of(testClient));
        when(invoiceRepository.findMaxInvoiceNumberWithPrefix(any())).thenReturn(Optional.empty());
        when(invoiceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // When
        Invoice invoice = invoiceService.createInvoice(request, "testuser");

        // Then
        assertThat(invoice.getSubtotal()).isEqualByComparingTo(BigDecimal.valueOf(250));
        assertThat(invoice.getTaxAmount()).isEqualByComparingTo(BigDecimal.valueOf(25));
        assertThat(invoice.getTotalAmount()).isEqualByComparingTo(BigDecimal.valueOf(275));
        assertThat(invoice.getStatus()).isEqualTo(Invoice.InvoiceStatus.DRAFT);
        assertThat(invoice.getInvoiceNumber()).startsWith("INV-");
        assertThat(invoice.getItems()).hasSize(2);

        verify(invoiceRepository).save(any());
    }

    @Test
    @DisplayName("Should throw when sending non-draft invoice")
    void shouldThrowWhenSendingNonDraftInvoice() {
        Invoice sentInvoice = Invoice.builder()
                .id(1L)
                .status(Invoice.InvoiceStatus.SENT)
                .issuedBy(testUser)
                .client(testClient)
                .build();

        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(sentInvoice));

        assertThatThrownBy(() -> invoiceService.sendInvoice(1L, "testuser"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Only DRAFT invoices can be sent");
    }

    @Test
    @DisplayName("Should mark invoice as paid")
    void shouldMarkInvoiceAsPaid() {
        Invoice sentInvoice = Invoice.builder()
                .id(1L).status(Invoice.InvoiceStatus.SENT)
                .issuedBy(testUser).client(testClient).build();

        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(sentInvoice));
        when(invoiceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        doNothing().when(emailService).sendPaymentConfirmation(any());

        Invoice result = invoiceService.markAsPaid(1L, "testuser");

        assertThat(result.getStatus()).isEqualTo(Invoice.InvoiceStatus.PAID);
        assertThat(result.getPaidDate()).isEqualTo(LocalDate.now());
        verify(emailService).sendPaymentConfirmation(result);
    }

    @Test
    @DisplayName("Should deny access to other user's invoice")
    void shouldDenyAccessToOtherUsersInvoice() {
        User otherUser = User.builder().id(2L).username("other").build();
        Invoice invoice = Invoice.builder().id(1L).issuedBy(otherUser).build();
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));

        assertThatThrownBy(() -> invoiceService.getInvoiceForUser(1L, "testuser"))
                .isInstanceOf(SecurityException.class);
    }
}
