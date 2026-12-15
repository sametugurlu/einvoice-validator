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
import java.util.Objects;
import java.util.function.Function;

/**
 * Rule 6: the invoice totals match the sum of the lines.
 * <ul>
 *   <li>net total = sum of line totals</li>
 *   <li>VAT total = sum of line VAT amounts</li>
 *   <li>grand total = sum of line totals + sum of line VAT amounts</li>
 * </ul>
 */
@Component
@Order(60)
public class InvoiceTotalsRule implements ValidationRule {

    @Override
    public List<ValidationError> validate(ParsedInvoice invoice) {
        List<ValidationError> errors = new ArrayList<>();
        if (invoice.lines().isEmpty()) {
            return errors;
        }
        BigDecimal lineNet = sum(invoice.lines(), ParsedLine::lineTotal);
        BigDecimal lineVat = sum(invoice.lines(), ParsedLine::vatAmount);

        compare(errors, ErrorCode.TOTAL_NET_MISMATCH, "netTotal", "Net total", invoice.netTotal(), lineNet);
        compare(errors, ErrorCode.TOTAL_VAT_MISMATCH, "vatTotal", "VAT total", invoice.vatTotal(), lineVat);
        BigDecimal expectedGrand = lineNet == null || lineVat == null ? null : lineNet.add(lineVat);
        compare(errors, ErrorCode.GRAND_TOTAL_MISMATCH, "grandTotal", "Grand total", invoice.grandTotal(), expectedGrand);
        return errors;
    }

    /** Sum of one line value, or null if any line lacks it (that is reported as a missing field). */
    private static BigDecimal sum(List<ParsedLine> lines, Function<ParsedLine, BigDecimal> value) {
        List<BigDecimal> values = lines.stream().map(value).toList();
        if (values.stream().anyMatch(Objects::isNull)) {
            return null;
        }
        return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static void compare(List<ValidationError> errors, ErrorCode code, String field, String label,
                                BigDecimal declared, BigDecimal expected) {
        if (declared == null || expected == null || Amounts.matches(expected, declared)) {
            return;
        }
        errors.add(new ValidationError(code, field,
                label + " " + declared.toPlainString() + " does not match the sum of the lines ("
                        + Amounts.format(expected) + ")"));
    }
}
