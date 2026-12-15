package io.github.sametugurlu.einvoice.rules;

import io.github.sametugurlu.einvoice.model.ErrorCode;
import io.github.sametugurlu.einvoice.model.ParsedInvoice;
import io.github.sametugurlu.einvoice.model.ParsedLine;
import io.github.sametugurlu.einvoice.model.ValidationError;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Rule 3: each line total equals quantity x unit price, within 0.01. */
@Component
@Order(30)
public class LineTotalRule implements ValidationRule {

    @Override
    public List<ValidationError> validate(ParsedInvoice invoice) {
        List<ValidationError> errors = new ArrayList<>();
        for (ParsedLine line : invoice.lines()) {
            if (line.quantity() == null || line.unitPrice() == null || line.lineTotal() == null) {
                continue;
            }
            BigDecimal expected = line.quantity().multiply(line.unitPrice());
            if (!Amounts.matches(expected, line.lineTotal())) {
                errors.add(new ValidationError(ErrorCode.LINE_TOTAL_MISMATCH, line.field("lineTotal"),
                        "Line total " + line.lineTotal().toPlainString() + " does not equal quantity x unit price ("
                                + Amounts.format(expected) + ")"));
            }
        }
        return errors;
    }
}
