package io.github.sametugurlu.einvoice.rules;

import io.github.sametugurlu.einvoice.model.ErrorCode;
import io.github.sametugurlu.einvoice.model.ParsedInvoice;
import io.github.sametugurlu.einvoice.model.ValidationError;
import io.github.sametugurlu.einvoice.repository.InvoiceRepository;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/** Rule 8: no invoice with the same number has been submitted before. */
@Component
@Order(80)
public class UniqueInvoiceNumberRule implements ValidationRule {

    private final InvoiceRepository invoiceRepository;

    public UniqueInvoiceNumberRule(InvoiceRepository invoiceRepository) {
        this.invoiceRepository = invoiceRepository;
    }

    @Override
    public List<ValidationError> validate(ParsedInvoice invoice) {
        String number = invoice.invoiceNumber();
        if (number != null && invoiceRepository.existsByInvoiceNumber(number)) {
            return List.of(new ValidationError(ErrorCode.DUPLICATE_INVOICE_NUMBER, "invoiceNumber",
                    "Invoice number " + number + " has already been submitted"));
        }
        return List.of();
    }
}
