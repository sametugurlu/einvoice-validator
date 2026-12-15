package io.github.sametugurlu.einvoice.dto;

import io.github.sametugurlu.einvoice.entity.ValidationStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Response of GET /api/invoices/{id}: the stored invoice and its validation result. */
public record InvoiceDetails(
        UUID id,
        String invoiceNumber,
        LocalDate issueDate,
        String sellerTaxId,
        String buyerTaxId,
        String currency,
        BigDecimal netTotal,
        BigDecimal vatTotal,
        BigDecimal grandTotal,
        List<InvoiceLineDto> lines,
        ValidationResult validation) {

    public record ValidationResult(ValidationStatus status, List<ValidationErrorDto> errors, Instant validatedAt) {
    }
}
