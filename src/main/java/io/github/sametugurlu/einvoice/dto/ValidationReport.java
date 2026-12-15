package io.github.sametugurlu.einvoice.dto;

import io.github.sametugurlu.einvoice.entity.ValidationStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Response of POST /api/invoices/validate. */
public record ValidationReport(
        UUID id,
        String invoiceNumber,
        ValidationStatus status,
        int errorCount,
        List<ValidationErrorDto> errors,
        Instant validatedAt) {
}
