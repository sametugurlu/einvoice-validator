package io.github.sametugurlu.einvoice.parser;

import io.github.sametugurlu.einvoice.exception.InvoiceParseException;
import io.github.sametugurlu.einvoice.model.ParsedInvoice;
import io.github.sametugurlu.einvoice.model.ParsedLine;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UblInvoiceParserTest {

    private static final String HEADER = """
            <Invoice xmlns="urn:oasis:names:specification:ubl:schema:xsd:Invoice-2"
                     xmlns:cac="urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2"
                     xmlns:cbc="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2">
            """;

    private final UblInvoiceParser parser = new UblInvoiceParser();

    @Test
    void parsesAllFieldsOfAFullInvoice() throws IOException {
        ParsedInvoice invoice = parser.parse(resource("/xml/full-invoice.xml"));

        assertThat(invoice.invoiceNumber()).isEqualTo("TST2026000000001");
        assertThat(invoice.issueDate()).isEqualTo(LocalDate.of(2026, 11, 20));
        assertThat(invoice.currency()).isEqualTo("TRY");
        assertThat(invoice.sellerTaxId()).isEqualTo("1234567890");
        assertThat(invoice.buyerTaxId()).isEqualTo("12345678950");
        assertThat(invoice.netTotal()).isEqualByComparingTo("300.00");
        assertThat(invoice.vatTotal()).isEqualByComparingTo("41.00");
        assertThat(invoice.grandTotal()).isEqualByComparingTo("341.00");

        assertThat(invoice.lines()).hasSize(2);
        ParsedLine first = invoice.lines().get(0);
        assertThat(first.lineNumber()).isEqualTo(1);
        assertThat(first.description()).isEqualTo("Yazilim lisansi");
        assertThat(first.quantity()).isEqualByComparingTo("2");
        assertThat(first.unitPrice()).isEqualByComparingTo("100.00");
        assertThat(first.lineTotal()).isEqualByComparingTo("200.00");
        assertThat(first.vatRate()).isEqualByComparingTo("20");
        assertThat(first.vatAmount()).isEqualByComparingTo("40.00");
        assertThat(invoice.lines().get(1).lineNumber()).isEqualTo(2);
    }

    @Test
    void missingElementsBecomeNullAndBlankValuesAreIgnored() {
        ParsedInvoice invoice = parser.parse(bytes(HEADER + """
                    <cbc:ID>   </cbc:ID>
                    <cac:InvoiceLine><cbc:ID>1</cbc:ID></cac:InvoiceLine>
                </Invoice>
                """));

        assertThat(invoice.invoiceNumber()).isNull();
        assertThat(invoice.issueDate()).isNull();
        assertThat(invoice.sellerTaxId()).isNull();
        assertThat(invoice.netTotal()).isNull();
        assertThat(invoice.lines()).singleElement().satisfies(line -> {
            assertThat(line.quantity()).isNull();
            assertThat(line.vatRate()).isNull();
        });
    }

    @Test
    void invoiceWithoutLinesHasAnEmptyLineList() {
        ParsedInvoice invoice = parser.parse(bytes(HEADER + "</Invoice>"));

        assertThat(invoice.lines()).isEmpty();
    }

    @Test
    void rejectsEmptyFile() {
        assertThatThrownBy(() -> parser.parse(new byte[0]))
                .isInstanceOf(InvoiceParseException.class)
                .hasMessageContaining("empty");
    }

    @Test
    void rejectsMalformedXml() {
        assertThatThrownBy(() -> parser.parse(bytes("<Invoice><unclosed></Invoice>")))
                .isInstanceOf(InvoiceParseException.class)
                .hasMessageContaining("not well-formed");
    }

    @Test
    void rejectsWrongRootElement() {
        assertThatThrownBy(() -> parser.parse(bytes("<Order xmlns=\"urn:example\"/>")))
                .isInstanceOf(InvoiceParseException.class)
                .hasMessageContaining("Root element");
    }

    @Test
    void rejectsDoctypeToPreventXxe() {
        String xxe = """
                <?xml version="1.0"?>
                <!DOCTYPE Invoice [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
                """ + HEADER + "<cbc:ID>&xxe;</cbc:ID></Invoice>";

        assertThatThrownBy(() -> parser.parse(bytes(xxe)))
                .isInstanceOf(InvoiceParseException.class)
                .hasMessageContaining("DOCTYPE");
    }

    @Test
    void rejectsNonNumericAmount() {
        String xml = HEADER + """
                    <cac:LegalMonetaryTotal><cbc:LineExtensionAmount>abc</cbc:LineExtensionAmount></cac:LegalMonetaryTotal>
                </Invoice>
                """;

        assertThatThrownBy(() -> parser.parse(bytes(xml)))
                .isInstanceOf(InvoiceParseException.class)
                .hasMessageContaining("netTotal");
    }

    @Test
    void rejectsAbsurdlyLargeAmount() {
        String xml = HEADER + """
                    <cac:InvoiceLine><cbc:InvoicedQuantity>1E+999999</cbc:InvoicedQuantity></cac:InvoiceLine>
                </Invoice>
                """;

        assertThatThrownBy(() -> parser.parse(bytes(xml)))
                .isInstanceOf(InvoiceParseException.class)
                .hasMessageContaining("lines[1].quantity")
                .hasMessageContaining("out of range");
    }

    @Test
    void rejectsInvalidDate() {
        String xml = HEADER + "<cbc:IssueDate>20/11/2026</cbc:IssueDate></Invoice>";

        assertThatThrownBy(() -> parser.parse(bytes(xml)))
                .isInstanceOf(InvoiceParseException.class)
                .hasMessageContaining("issueDate");
    }

    private static byte[] bytes(String xml) {
        return xml.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] resource(String path) throws IOException {
        try (InputStream in = UblInvoiceParserTest.class.getResourceAsStream(path)) {
            return in.readAllBytes();
        }
    }
}
