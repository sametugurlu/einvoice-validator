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

class LineTotalRuleTest {

    private final LineTotalRule rule = new LineTotalRule();

    @Test
    void matchingLinesPass() {
        assertThat(rule.validate(validInvoice().build())).isEmpty();
    }

    @ParameterizedTest(name = "{0} x {1} declared as {2} is accepted")
    @CsvSource({
            "3, 33.33, 99.99",
            "3, 33.333, 99.99",   // 99.999 is 0.009 away
            "2, 10.00, 20.01",    // exactly at the 0.01 tolerance
            "2, 10.00, 19.99",
            "0, 10.00, 0.00",
            "1.5, 2.50, 3.75"
    })
    void acceptsTotalsWithinTolerance(String qty, String price, String total) {
        assertThat(rule.validate(validInvoice().lines(line(1, qty, price, total, "20", "0")).build())).isEmpty();
    }

    @Test
    void reportsTotalJustOutsideTolerance() {
        List<ValidationError> errors = rule.validate(
                validInvoice().lines(line(1, "2", "10.00", "20.02", "20", "4.00")).build());

        assertThat(errors).singleElement().satisfies(e -> {
            assertThat(e.code()).isEqualTo(ErrorCode.LINE_TOTAL_MISMATCH);
            assertThat(e.field()).isEqualTo("lines[1].lineTotal");
            assertThat(e.message()).contains("20.00");
        });
    }

    @Test
    void reportsOnlyTheWrongLine() {
        List<ValidationError> errors = rule.validate(validInvoice().lines(
                line(1, "1", "10", "10", "20", "2"),
                line(2, "3", "10", "25", "20", "5")).build());

        assertThat(errors).extracting(ValidationError::field).containsExactly("lines[2].lineTotal");
    }

    @Test
    void skipsLinesWithMissingValues() {
        assertThat(rule.validate(validInvoice().lines(line(1, null, "10", "999", "20", "2")).build())).isEmpty();
    }
}
