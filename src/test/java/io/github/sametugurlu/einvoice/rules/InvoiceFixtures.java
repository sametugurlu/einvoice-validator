package io.github.sametugurlu.einvoice.rules;

import io.github.sametugurlu.einvoice.model.ParsedInvoice;
import io.github.sametugurlu.einvoice.model.ParsedLine;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Builds valid test invoices that a test can then break one field at a time. */
public final class InvoiceFixtures {

    public static final String VALID_VKN = "1234567890";
    public static final String VALID_TCKN = "12345678950";

    private InvoiceFixtures() {
    }

    public static Builder validInvoice() {
        return new Builder();
    }

    public static ParsedLine line(int number, String qty, String price, String total, String rate, String vat) {
        return new ParsedLine(number, "Item " + number, dec(qty), dec(price), dec(total), dec(rate), dec(vat));
    }

    static BigDecimal dec(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    public static final class Builder {
        private String invoiceNumber = "TST2026000000001";
        private LocalDate issueDate = LocalDate.of(2026, 11, 20);
        private String currency = "TRY";
        private String sellerTaxId = VALID_VKN;
        private String buyerTaxId = VALID_TCKN;
        private List<ParsedLine> lines = new ArrayList<>(List.of(
                line(1, "2", "100.00", "200.00", "20", "40.00"),
                line(2, "1", "100.00", "100.00", "1", "1.00")));
        private BigDecimal netTotal = dec("300.00");
        private BigDecimal vatTotal = dec("41.00");
        private BigDecimal grandTotal = dec("341.00");

        public Builder invoiceNumber(String value) {
            invoiceNumber = value;
            return this;
        }

        public Builder issueDate(LocalDate value) {
            issueDate = value;
            return this;
        }

        public Builder currency(String value) {
            currency = value;
            return this;
        }

        public Builder sellerTaxId(String value) {
            sellerTaxId = value;
            return this;
        }

        public Builder buyerTaxId(String value) {
            buyerTaxId = value;
            return this;
        }

        public Builder lines(ParsedLine... value) {
            lines = new ArrayList<>(List.of(value));
            return this;
        }

        public Builder netTotal(String value) {
            netTotal = dec(value);
            return this;
        }

        public Builder vatTotal(String value) {
            vatTotal = dec(value);
            return this;
        }

        public Builder grandTotal(String value) {
            grandTotal = dec(value);
            return this;
        }

        public ParsedInvoice build() {
            return new ParsedInvoice(invoiceNumber, issueDate, currency, sellerTaxId, buyerTaxId,
                    lines, netTotal, vatTotal, grandTotal);
        }
    }
}
