package io.github.sametugurlu.einvoice.service;

import io.github.sametugurlu.einvoice.dto.InvoiceDetails;
import io.github.sametugurlu.einvoice.dto.InvoiceSummary;
import io.github.sametugurlu.einvoice.dto.PageResponse;
import io.github.sametugurlu.einvoice.entity.Invoice;
import io.github.sametugurlu.einvoice.entity.InvoiceLine;
import io.github.sametugurlu.einvoice.entity.ValidationErrorEntity;
import io.github.sametugurlu.einvoice.entity.ValidationStatus;
import io.github.sametugurlu.einvoice.exception.InvoiceNotFoundException;
import io.github.sametugurlu.einvoice.repository.InvoiceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InvoiceQueryServiceTest {

    @Mock
    private InvoiceRepository repository;

    @InjectMocks
    private InvoiceQueryService service;

    @Test
    void getByIdReturnsInvoiceWithLinesAndValidationResult() {
        UUID id = UUID.randomUUID();
        Invoice invoice = invoice("INV-1", ValidationStatus.INVALID);
        InvoiceLine line = new InvoiceLine();
        line.setLineNumber(1);
        line.setDescription("Item");
        line.setVatRate(new BigDecimal("18"));
        invoice.addLine(line);
        invoice.addError(new ValidationErrorEntity("INVALID_VAT_RATE", "lines[1].vatRate", "bad rate"));
        when(repository.findById(id)).thenReturn(Optional.of(invoice));

        InvoiceDetails details = service.getById(id);

        assertThat(details.invoiceNumber()).isEqualTo("INV-1");
        assertThat(details.lines()).singleElement().satisfies(l -> {
            assertThat(l.description()).isEqualTo("Item");
            assertThat(l.vatRate()).isEqualByComparingTo("18");
        });
        assertThat(details.validation().status()).isEqualTo(ValidationStatus.INVALID);
        assertThat(details.validation().errors()).singleElement()
                .satisfies(e -> assertThat(e.code()).isEqualTo("INVALID_VAT_RATE"));
    }

    @Test
    void getByIdThrowsWhenMissing() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(id))
                .isInstanceOf(InvoiceNotFoundException.class)
                .hasMessageContaining(id.toString());
    }

    @Test
    void listWithoutStatusReturnsAllNewestFirst() {
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        when(repository.findAll(pageable.capture())).thenAnswer(inv -> new PageImpl<>(
                List.of(invoice("INV-2", ValidationStatus.VALID), invoice("INV-1", ValidationStatus.INVALID)),
                inv.getArgument(0), 7));

        PageResponse<InvoiceSummary> page = service.list(null, 0, 2);

        assertThat(page.content()).extracting(InvoiceSummary::invoiceNumber).containsExactly("INV-2", "INV-1");
        assertThat(page.page()).isZero();
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(7);
        assertThat(page.totalPages()).isEqualTo(4);
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by(Sort.Direction.DESC, "createdAt"));
        verify(repository, never()).findAllByStatus(any(), any());
    }

    @Test
    void listWithStatusFiltersByStatus() {
        when(repository.findAllByStatus(eq(ValidationStatus.INVALID), any())).thenReturn(
                new PageImpl<>(List.of(invoice("INV-1", ValidationStatus.INVALID)), PageRequest.of(1, 5), 6));

        PageResponse<InvoiceSummary> page = service.list(ValidationStatus.INVALID, 1, 5);

        assertThat(page.content()).singleElement()
                .satisfies(s -> assertThat(s.status()).isEqualTo(ValidationStatus.INVALID));
        assertThat(page.page()).isEqualTo(1);
        verify(repository, never()).findAll(any(Pageable.class));
    }

    private static Invoice invoice(String number, ValidationStatus status) {
        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber(number);
        invoice.setStatus(status);
        invoice.setCreatedAt(Instant.parse("2026-12-15T07:00:00Z"));
        return invoice;
    }
}
