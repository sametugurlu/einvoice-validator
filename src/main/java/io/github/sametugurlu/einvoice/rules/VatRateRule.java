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

/** Rule 4: every line uses one of the Turkish VAT (KDV) rates 0, 1, 10 or 20 percent. */
@Component
@Order(40)
public class VatRateRule implements ValidationRule {

    static final List<BigDecimal> ALLOWED_RATES = List.of(
            BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.TEN, BigDecimal.valueOf(20));

    @Override
    public List<ValidationError> validate(ParsedInvoice invoice) {
        List<ValidationError> errors = new ArrayList<>();
        for (ParsedLine line : invoice.lines()) {
            BigDecimal rate = line.vatRate();
            if (rate != null && ALLOWED_RATES.stream().noneMatch(allowed -> allowed.compareTo(rate) == 0)) {
                errors.add(new ValidationError(ErrorCode.INVALID_VAT_RATE, line.field("vatRate"),
                        "VAT rate " + rate.toPlainString() + "% is not allowed; use 0, 1, 10 or 20"));
            }
        }
        return errors;
    }
}
