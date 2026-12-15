package io.github.sametugurlu.einvoice.model;

/**
 * One rule violation. {@code field} points at the offending value, for example
 * {@code sellerTaxId} or {@code lines[2].vatAmount}.
 */
public record ValidationError(ErrorCode code, String field, String message) {
}
