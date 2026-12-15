package io.github.sametugurlu.einvoice.rules;

import io.github.sametugurlu.einvoice.model.ErrorCode;
import io.github.sametugurlu.einvoice.model.ParsedInvoice;
import io.github.sametugurlu.einvoice.model.ValidationError;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.github.sametugurlu.einvoice.rules.InvoiceFixtures.line;
import static io.github.sametugurlu.einvoice.rules.InvoiceFixtures.validInvoice;
import static org.assertj.core.api.Assertions.assertThat;

class RequiredFieldsRuleTest {

    private final RequiredFieldsRule rule = new RequiredFieldsRule();

    @Test
    void completeInvoicePasses() {
        assertThat(rule.validate(validInvoice().build())).isEmpty();
    }

    @Test
    void reportsEveryMissingHeaderFieldAndTotal() {
        ParsedInvoice invoice = new ParsedInvoice(null, null, null, null, null, List.of(), null, null, null);

        List<ValidationError> errors = rule.validate(invoice);

        assertThat(errors).allMatch(e -> e.code() == ErrorCode.REQUIRED_FIELD_MISSING);
        assertThat(errors).extracting(ValidationError::field).containsExactly(
                "invoiceNumber", "issueDate", "sellerTaxId", "buyerTaxId", "currency",
                "lines", "netTotal", "vatTotal", "grandTotal");
    }

    @Test
    void reportsMissingInvoiceNumberOnly() {
        List<ValidationError> errors = rule.validate(validInvoice().invoiceNumber(null).build());

        assertThat(errors).singleElement().satisfies(e -> {
            assertThat(e.field()).isEqualTo("invoiceNumber");
            assertThat(e.message()).contains("invoiceNumber");
        });
    }

    @Test
    void reportsMissingLineFieldsWithLinePosition() {
        ParsedInvoice invoice = validInvoice()
                .lines(line(1, "1", "10", "10", "20", "2"), line(2, null, "10", null, "20", null))
                .build();

        assertThat(rule.validate(invoice)).extracting(ValidationError::field)
                .containsExactly("lines[2].quantity", "lines[2].lineTotal", "lines[2].vatAmount");
    }
}
