package io.github.sametugurlu.einvoice.model;

import java.math.BigDecimal;

/**
 * One invoice line. {@code lineNumber} is the 1-based position of the line in the
 * document and is used to point validation errors at the right line.
 */
public record ParsedLine(
        int lineNumber,
        String description,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        BigDecimal vatRate,
        BigDecimal vatAmount) {

    /** Field path used in validation errors, for example {@code lines[2].vatRate}. */
    public String field(String name) {
        return "lines[" + lineNumber + "]." + name;
    }
}
