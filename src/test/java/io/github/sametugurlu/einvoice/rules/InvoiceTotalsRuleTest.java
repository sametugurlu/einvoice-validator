package io.github.sametugurlu.einvoice.rules;

import io.github.sametugurlu.einvoice.model.ErrorCode;
import io.github.sametugurlu.einvoice.model.ValidationError;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.github.sametugurlu.einvoice.rules.InvoiceFixtures.line;
import static io.github.sametugurlu.einvoice.rules.InvoiceFixtures.validInvoice;
import static org.assertj.core.api.Assertions.assertThat;

class InvoiceTotalsRuleTest {

    private final InvoiceTotalsRule rule = new InvoiceTotalsRule();

    @Test
    void matchingTotalsPass() {
        assertThat(rule.validate(validInvoice().build())).isEmpty();
    }

    @Test
    void acceptsRoundingWithinTolerance() {
        assertThat(rule.validate(validInvoice().netTotal("300.01").vatTotal("40.99").grandTotal("341.01").build()))
                .isEmpty();
    }

    @Test
    void reportsWrongNetTotal() {
        List<ValidationError> errors = rule.validate(validInvoice().netTotal("310.00").build());

        assertThat(errors).singleElement().satisfies(e -> {
            assertThat(e.code()).isEqualTo(ErrorCode.TOTAL_NET_MISMATCH);
            assertThat(e.field()).isEqualTo("netTotal");
            assertThat(e.message()).contains("300.00");
        });
    }

    @Test
    void reportsWrongVatTotal() {
        assertThat(rule.validate(validInvoice().vatTotal("60.00").build()))
                .extracting(ValidationError::code)
                .containsExactly(ErrorCode.TOTAL_VAT_MISMATCH);
    }

    @Test
    void reportsWrongGrandTotal() {
        assertThat(rule.validate(validInvoice().grandTotal("360.00").build()))
                .extracting(ValidationError::code)
                .containsExactly(ErrorCode.GRAND_TOTAL_MISMATCH);
    }

    @Test
    void reportsAllThreeWhenEverythingIsOff() {
        assertThat(rule.validate(validInvoice().netTotal("1").vatTotal("1").grandTotal("1").build()))
                .extracting(ValidationError::code)
                .containsExactly(ErrorCode.TOTAL_NET_MISMATCH, ErrorCode.TOTAL_VAT_MISMATCH,
                        ErrorCode.GRAND_TOTAL_MISMATCH);
    }

    @Test
    void skipsTotalsThatCannotBeComputed() {
        // line 2 has no VAT amount: VAT and grand total cannot be checked, net total still can
        List<ValidationError> errors = rule.validate(validInvoice()
                .lines(line(1, "1", "100", "100", "20", "20"), line(2, "1", "50", "50", "20", null))
                .netTotal("999").vatTotal("999").grandTotal("999")
                .build());

        assertThat(errors).extracting(ValidationError::code).containsExactly(ErrorCode.TOTAL_NET_MISMATCH);
    }

    @Test
    void skipsMissingDeclaredTotals() {
        assertThat(rule.validate(validInvoice().netTotal(null).vatTotal(null).grandTotal(null).build())).isEmpty();
    }

    @Test
    void skipsInvoiceWithoutLines() {
        assertThat(rule.validate(validInvoice().lines().build())).isEmpty();
    }
}
