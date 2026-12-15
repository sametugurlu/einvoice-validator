package io.github.sametugurlu.einvoice.dto;

import io.github.sametugurlu.einvoice.entity.ValidationStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One row of GET /api/invoices. */
public record InvoiceSummary(
        UUID id,
        String invoiceNumber,
        LocalDate issueDate,
        String sellerTaxId,
        String buyerTaxId,
        BigDecimal grandTotal,
        String currency,
        ValidationStatus status,
        int errorCount,
        Instant validatedAt) {
}
