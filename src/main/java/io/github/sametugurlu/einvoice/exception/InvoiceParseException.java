package io.github.sametugurlu.einvoice.exception;

/**
 * The uploaded document cannot be read as an invoice at all (not XML, wrong root
 * element, a value of the wrong type). Such documents are rejected and not stored.
 */
public class InvoiceParseException extends RuntimeException {

    public InvoiceParseException(String message) {
        super(message);
    }

    public InvoiceParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
