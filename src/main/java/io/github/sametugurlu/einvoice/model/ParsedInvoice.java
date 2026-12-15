package io.github.sametugurlu.einvoice.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * An invoice as read from the XML document. Every field except {@code lines} may be
 * null when the element is missing; reporting missing data is the job of the rules.
 */
public record ParsedInvoice(
        String invoiceNumber,
        LocalDate issueDate,
        String currency,
        String sellerTaxId,
        String buyerTaxId,
        List<ParsedLine> lines,
        BigDecimal netTotal,
        BigDecimal vatTotal,
        BigDecimal grandTotal) {

    public ParsedInvoice {
        lines = lines == null ? List.of() : List.copyOf(lines);
    }
}
