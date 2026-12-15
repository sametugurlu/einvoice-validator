package io.github.sametugurlu.einvoice.rules;

import io.github.sametugurlu.einvoice.model.ErrorCode;
import io.github.sametugurlu.einvoice.model.ValidationError;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static io.github.sametugurlu.einvoice.rules.InvoiceFixtures.line;
import static io.github.sametugurlu.einvoice.rules.InvoiceFixtures.validInvoice;
import static org.assertj.core.api.Assertions.assertThat;

class LineVatAmountRuleTest {

    private final LineVatAmountRule rule = new LineVatAmountRule();

    @ParameterizedTest(name = "{1}% of {0} declared as {2} is accepted")
    @CsvSource({
            "200.00, 20, 40.00",
            "100.00, 1, 1.00",
            "100.00, 0, 0.00",
            "33.33, 10, 3.33",    // 3.333 rounds to 3.33
            "0.25, 10, 0.03",     // 0.025 rounds half-up to 0.03
            "0.25, 10, 0.02",     // still within the 0.01 tolerance
            "200.00, 20, 40.01"   // at the tolerance boundary
    })
    void acceptsMatchingVat(String total, String rate, String vat) {
        assertThat(rule.validate(validInvoice().lines(line(1, "1", total, total, rate, vat)).build())).isEmpty();
    }

    @Test
    void reportsWrongVatAmount() {
        List<ValidationError> errors = rule.validate(
                validInvoice().lines(line(1, "1", "200.00", "200.00", "20", "36.00")).build());

        assertThat(errors).singleElement().satisfies(e -> {
            assertThat(e.code()).isEqualTo(ErrorCode.LINE_VAT_MISMATCH);
            assertThat(e.field()).isEqualTo("lines[1].vatAmount");
            assertThat(e.message()).contains("40.00");
        });
    }

    @Test
    void reportsVatJustOutsideTolerance() {
        assertThat(rule.validate(validInvoice().lines(line(1, "1", "200", "200", "20", "40.02")).build()))
                .extracting(ValidationError::code)
                .containsExactly(ErrorCode.LINE_VAT_MISMATCH);
    }

    @Test
    void skipsLinesWithMissingValues() {
        assertThat(rule.validate(validInvoice().lines(line(1, "1", "200", "200", null, "99")).build())).isEmpty();
    }
}
