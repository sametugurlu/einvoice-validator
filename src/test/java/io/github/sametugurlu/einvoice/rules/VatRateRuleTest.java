package io.github.sametugurlu.einvoice.rules;

import io.github.sametugurlu.einvoice.model.ErrorCode;
import io.github.sametugurlu.einvoice.model.ValidationError;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static io.github.sametugurlu.einvoice.rules.InvoiceFixtures.line;
import static io.github.sametugurlu.einvoice.rules.InvoiceFixtures.validInvoice;
import static org.assertj.core.api.Assertions.assertThat;

class VatRateRuleTest {

    private final VatRateRule rule = new VatRateRule();

    @ParameterizedTest
    @ValueSource(strings = {"0", "1", "10", "20", "20.00", "1.0", "0.00"})
    void acceptsAllowedRates(String rate) {
        assertThat(rule.validate(validInvoice().lines(line(1, "1", "100", "100", rate, "0")).build())).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"18", "8", "5", "-20", "20.5", "100"})
    void reportsOtherRates(String rate) {
        assertThat(rule.validate(validInvoice().lines(line(1, "1", "100", "100", rate, "0")).build()))
                .singleElement()
                .satisfies(e -> {
                    assertThat(e.code()).isEqualTo(ErrorCode.INVALID_VAT_RATE);
                    assertThat(e.field()).isEqualTo("lines[1].vatRate");
                });
    }

    @Test
    void reportsEachBadLine() {
        assertThat(rule.validate(validInvoice().lines(
                line(1, "1", "100", "100", "18", "18"),
                line(2, "1", "100", "100", "20", "20"),
                line(3, "1", "100", "100", "8", "8")).build()))
                .extracting(ValidationError::field)
                .containsExactly("lines[1].vatRate", "lines[3].vatRate");
    }

    @Test
    void skipsMissingRate() {
        assertThat(rule.validate(validInvoice().lines(line(1, "1", "100", "100", null, "0")).build())).isEmpty();
    }
}
