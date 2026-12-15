package io.github.sametugurlu.einvoice.dto;

import java.math.BigDecimal;

public record InvoiceLineDto(
        int lineNumber,
        String description,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        BigDecimal vatRate,
        BigDecimal vatAmount) {
}
