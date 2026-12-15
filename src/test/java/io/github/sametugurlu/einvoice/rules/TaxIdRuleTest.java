package io.github.sametugurlu.einvoice.rules;

import io.github.sametugurlu.einvoice.model.ErrorCode;
import io.github.sametugurlu.einvoice.model.ValidationError;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static io.github.sametugurlu.einvoice.rules.InvoiceFixtures.VALID_TCKN;
import static io.github.sametugurlu.einvoice.rules.InvoiceFixtures.VALID_VKN;
import static io.github.sametugurlu.einvoice.rules.InvoiceFixtures.validInvoice;
import static org.assertj.core.api.Assertions.assertThat;

class TaxIdRuleTest {

    private final TaxIdRule rule = new TaxIdRule();

    @Test
    void validVknAndTcknPass() {
        assertThat(rule.validate(validInvoice().sellerTaxId(VALID_VKN).buyerTaxId(VALID_TCKN).build())).isEmpty();
    }

    @Test
    void reportsVknWithWrongCheckDigit() {
        List<ValidationError> errors = rule.validate(validInvoice().sellerTaxId("1234567891").build());

        assertThat(errors).singleElement().satisfies(e -> {
            assertThat(e.code()).isEqualTo(ErrorCode.INVALID_VKN);
            assertThat(e.field()).isEqualTo("sellerTaxId");
        });
    }

    @Test
    void reportsTcknWithWrongCheckDigit() {
        List<ValidationError> errors = rule.validate(validInvoice().buyerTaxId("12345678951").build());

        assertThat(errors).singleElement().satisfies(e -> {
            assertThat(e.code()).isEqualTo(ErrorCode.INVALID_TCKN);
            assertThat(e.field()).isEqualTo("buyerTaxId");
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"123", "123456789012", "12345ABCDE", " 1234567890", "123-456-78"})
    void reportsWrongFormat(String taxId) {
        assertThat(rule.validate(validInvoice().buyerTaxId(taxId).build()))
                .extracting(ValidationError::code)
                .containsExactly(ErrorCode.INVALID_TAX_ID_FORMAT);
    }

    @Test
    void reportsBothPartiesIndependently() {
        assertThat(rule.validate(validInvoice().sellerTaxId("1234567891").buyerTaxId("abc").build()))
                .extracting(ValidationError::field)
                .containsExactly("sellerTaxId", "buyerTaxId");
    }

    @Test
    void skipsMissingTaxIds() {
        assertThat(rule.validate(validInvoice().sellerTaxId(null).buyerTaxId(null).build())).isEmpty();
    }
}
