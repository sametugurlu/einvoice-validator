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

/** Rule 5: each line's VAT amount equals line total x VAT rate, within 0.01. */
@Component
@Order(50)
public class LineVatAmountRule implements ValidationRule {

    @Override
    public List<ValidationError> validate(ParsedInvoice invoice) {
        List<ValidationError> errors = new ArrayList<>();
        for (ParsedLine line : invoice.lines()) {
            if (line.lineTotal() == null || line.vatRate() == null || line.vatAmount() == null) {
                continue;
            }
            BigDecimal expected = Amounts.vatOf(line.lineTotal(), line.vatRate());
            if (!Amounts.matches(expected, line.vatAmount())) {
                errors.add(new ValidationError(ErrorCode.LINE_VAT_MISMATCH, line.field("vatAmount"),
                        "VAT amount " + line.vatAmount().toPlainString() + " does not equal line total x "
                                + line.vatRate().toPlainString() + "% (" + Amounts.format(expected) + ")"));
            }
        }
        return errors;
    }
}
