package io.github.sametugurlu.einvoice.service;

import io.github.sametugurlu.einvoice.dto.ValidationReport;
import io.github.sametugurlu.einvoice.entity.Invoice;
import io.github.sametugurlu.einvoice.entity.InvoiceLine;
import io.github.sametugurlu.einvoice.entity.ValidationErrorEntity;
import io.github.sametugurlu.einvoice.entity.ValidationStatus;
import io.github.sametugurlu.einvoice.exception.InvoiceParseException;
import io.github.sametugurlu.einvoice.model.ErrorCode;
import io.github.sametugurlu.einvoice.model.ParsedInvoice;
import io.github.sametugurlu.einvoice.model.ValidationError;
import io.github.sametugurlu.einvoice.parser.UblInvoiceParser;
import io.github.sametugurlu.einvoice.repository.InvoiceRepository;
import io.github.sametugurlu.einvoice.rules.ValidationRule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static io.github.sametugurlu.einvoice.rules.InvoiceFixtures.validInvoice;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InvoiceValidationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-15T07:00:00.123456789Z");
    private static final Instant NOW_MILLIS = Instant.parse("2026-12-15T07:00:00.123Z");
    private static final byte[] XML = "<Invoice/>".getBytes(StandardCharsets.UTF_8);

    @Mock
    private UblInvoiceParser parser;
    @Mock
    private InvoiceRepository repository;
    @Mock
    private ValidationRule firstRule;
    @Mock
    private ValidationRule secondRule;

    private InvoiceValidationService service;

    @BeforeEach
    void setUp() {
        service = new InvoiceValidationService(parser, List.of(firstRule, secondRule), repository,
                Clock.fixed(NOW, ZoneId.of("Europe/Istanbul")));
    }

    @Test
    void invoiceIsValidWhenNoRuleReportsAnError() {
        ParsedInvoice parsed = validInvoice().build();
        when(parser.parse(XML)).thenReturn(parsed);
        when(firstRule.validate(parsed)).thenReturn(List.of());
        when(secondRule.validate(parsed)).thenReturn(List.of());
        when(repository.save(any(Invoice.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ValidationReport report = service.validate(XML);

        assertThat(report.status()).isEqualTo(ValidationStatus.VALID);
        assertThat(report.errors()).isEmpty();
        assertThat(report.errorCount()).isZero();
        assertThat(report.invoiceNumber()).isEqualTo(parsed.invoiceNumber());
        assertThat(report.validatedAt()).isEqualTo(NOW_MILLIS);
        verify(repository).lockInvoiceNumber(parsed.invoiceNumber());
    }

    @Test
    void invoiceIsInvalidAndCollectsErrorsFromAllRulesInOrder() {
        ParsedInvoice parsed = validInvoice().build();
        when(parser.parse(XML)).thenReturn(parsed);
        when(firstRule.validate(parsed)).thenReturn(List.of(
                new ValidationError(ErrorCode.INVALID_VKN, "sellerTaxId", "bad seller")));
        when(secondRule.validate(parsed)).thenReturn(List.of(
                new ValidationError(ErrorCode.LINE_VAT_MISMATCH, "lines[1].vatAmount", "bad vat"),
                new ValidationError(ErrorCode.GRAND_TOTAL_MISMATCH, "grandTotal", "bad total")));
        when(repository.save(any(Invoice.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ValidationReport report = service.validate(XML);

        assertThat(report.status()).isEqualTo(ValidationStatus.INVALID);
        assertThat(report.errorCount()).isEqualTo(3);
        assertThat(report.errors()).extracting("code")
                .containsExactly("INVALID_VKN", "LINE_VAT_MISMATCH", "GRAND_TOTAL_MISMATCH");
        assertThat(report.errors().get(1).field()).isEqualTo("lines[1].vatAmount");
    }

    @Test
    void storesParsedFieldsLinesErrorsAndRawXml() {
        ParsedInvoice parsed = validInvoice().build();
        when(parser.parse(XML)).thenReturn(parsed);
        when(firstRule.validate(parsed)).thenReturn(List.of(
                new ValidationError(ErrorCode.ISSUE_DATE_IN_FUTURE, "issueDate", "future")));
        when(secondRule.validate(parsed)).thenReturn(List.of());
        ArgumentCaptor<Invoice> saved = ArgumentCaptor.forClass(Invoice.class);
        when(repository.save(saved.capture())).thenAnswer(invocation -> invocation.getArgument(0));

        service.validate(XML);

        Invoice invoice = saved.getValue();
        assertThat(invoice.getRawXml()).isEqualTo("<Invoice/>");
        assertThat(invoice.getSellerTaxId()).isEqualTo(parsed.sellerTaxId());
        assertThat(invoice.getGrandTotal()).isEqualByComparingTo(parsed.grandTotal());
        assertThat(invoice.getCreatedAt()).isEqualTo(NOW_MILLIS);
        assertThat(invoice.getLines()).extracting(InvoiceLine::getLineNumber).containsExactly(1, 2);
        assertThat(invoice.getLines().get(0).getInvoice()).isSameAs(invoice);
        assertThat(invoice.getErrors()).singleElement().satisfies(e -> {
            assertThat(e.getCode()).isEqualTo("ISSUE_DATE_IN_FUTURE");
            assertThat(e.getPosition()).isZero();
            assertThat(e.getInvoice()).isSameAs(invoice);
        });
        assertThat(invoice.getErrors()).extracting(ValidationErrorEntity::getField).containsExactly("issueDate");
    }

    @Test
    void doesNotLockWhenInvoiceNumberIsMissing() {
        ParsedInvoice parsed = validInvoice().invoiceNumber(null).build();
        when(parser.parse(XML)).thenReturn(parsed);
        when(firstRule.validate(parsed)).thenReturn(List.of());
        when(secondRule.validate(parsed)).thenReturn(List.of());
        when(repository.save(any(Invoice.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.validate(XML);

        verify(repository, never()).lockInvoiceNumber(any());
    }

    @Test
    void unreadableDocumentIsNotStored() {
        when(parser.parse(XML)).thenThrow(new InvoiceParseException("not XML"));

        assertThatThrownBy(() -> service.validate(XML)).isInstanceOf(InvoiceParseException.class);
        verify(repository, never()).save(any());
    }
}
