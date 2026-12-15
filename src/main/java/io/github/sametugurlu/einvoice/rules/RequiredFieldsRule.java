package io.github.sametugurlu.einvoice.rules;

import io.github.sametugurlu.einvoice.model.ErrorCode;
import io.github.sametugurlu.einvoice.model.ParsedInvoice;
import io.github.sametugurlu.einvoice.model.ParsedLine;
import io.github.sametugurlu.einvoice.model.ValidationError;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** Rule 1: the header fields, at least one line, every line's amounts and the totals exist. */
@Component
@Order(10)
public class RequiredFieldsRule implements ValidationRule {

    @Override
    public List<ValidationError> validate(ParsedInvoice invoice) {
        List<ValidationError> errors = new ArrayList<>();
        require(errors, invoice.invoiceNumber(), "invoiceNumber");
        require(errors, invoice.issueDate(), "issueDate");
        require(errors, invoice.sellerTaxId(), "sellerTaxId");
        require(errors, invoice.buyerTaxId(), "buyerTaxId");
        require(errors, invoice.currency(), "currency");

        if (invoice.lines().isEmpty()) {
            errors.add(missing("lines", "Invoice must have at least one line item"));
        }
        for (ParsedLine line : invoice.lines()) {
            require(errors, line.quantity(), line.field("quantity"));
            require(errors, line.unitPrice(), line.field("unitPrice"));
            require(errors, line.lineTotal(), line.field("lineTotal"));
            require(errors, line.vatRate(), line.field("vatRate"));
            require(errors, line.vatAmount(), line.field("vatAmount"));
        }

        require(errors, invoice.netTotal(), "netTotal");
        require(errors, invoice.vatTotal(), "vatTotal");
        require(errors, invoice.grandTotal(), "grandTotal");
        return errors;
    }

    private static void require(List<ValidationError> errors, Object value, String field) {
        if (value == null) {
            errors.add(missing(field, "Required field '" + field + "' is missing"));
        }
    }

    private static ValidationError missing(String field, String message) {
        return new ValidationError(ErrorCode.REQUIRED_FIELD_MISSING, field, message);
    }
}
