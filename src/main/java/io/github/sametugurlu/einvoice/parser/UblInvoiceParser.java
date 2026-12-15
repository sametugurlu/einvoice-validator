package io.github.sametugurlu.einvoice.parser;

import io.github.sametugurlu.einvoice.exception.InvoiceParseException;
import io.github.sametugurlu.einvoice.model.ParsedInvoice;
import io.github.sametugurlu.einvoice.model.ParsedLine;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads a simplified UBL-TR invoice. Only the elements the validation rules need are read;
 * anything else in the document is ignored.
 */
@Component
public class UblInvoiceParser {

    static final String INVOICE_NS = "urn:oasis:names:specification:ubl:schema:xsd:Invoice-2";
    static final String CAC = "urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2";
    static final String CBC = "urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2";

    /** Upper bounds that keep amounts sane and arithmetic cheap (rejects values like 1E+999999). */
    private static final int MAX_INTEGER_DIGITS = 18;
    private static final int MAX_FRACTION_DIGITS = 6;

    private final DocumentBuilderFactory factory = secureFactory();

    public ParsedInvoice parse(byte[] xml) {
        if (xml == null || xml.length == 0) {
            throw new InvoiceParseException("The uploaded file is empty");
        }
        Element root = readDocument(xml).getDocumentElement();
        if (!"Invoice".equals(root.getLocalName()) || !INVOICE_NS.equals(root.getNamespaceURI())) {
            throw new InvoiceParseException("Root element must be Invoice in namespace " + INVOICE_NS);
        }

        Element monetaryTotal = child(root, CAC, "LegalMonetaryTotal");
        Element taxTotal = child(root, CAC, "TaxTotal");

        return new ParsedInvoice(
                text(child(root, CBC, "ID")),
                date(child(root, CBC, "IssueDate"), "issueDate"),
                text(child(root, CBC, "DocumentCurrencyCode")),
                partyTaxId(child(root, CAC, "AccountingSupplierParty")),
                partyTaxId(child(root, CAC, "AccountingCustomerParty")),
                lines(root),
                decimal(child(monetaryTotal, CBC, "LineExtensionAmount"), "netTotal"),
                decimal(child(taxTotal, CBC, "TaxAmount"), "vatTotal"),
                decimal(child(monetaryTotal, CBC, "TaxInclusiveAmount"), "grandTotal"));
    }

    private List<ParsedLine> lines(Element root) {
        List<ParsedLine> lines = new ArrayList<>();
        int lineNumber = 0;
        for (Element line : children(root, CAC, "InvoiceLine")) {
            lineNumber++;
            String prefix = "lines[" + lineNumber + "].";
            Element lineTax = child(line, CAC, "TaxTotal");
            lines.add(new ParsedLine(
                    lineNumber,
                    text(child(child(line, CAC, "Item"), CBC, "Name")),
                    decimal(child(line, CBC, "InvoicedQuantity"), prefix + "quantity"),
                    decimal(child(child(line, CAC, "Price"), CBC, "PriceAmount"), prefix + "unitPrice"),
                    decimal(child(line, CBC, "LineExtensionAmount"), prefix + "lineTotal"),
                    decimal(child(child(lineTax, CAC, "TaxSubtotal"), CBC, "Percent"), prefix + "vatRate"),
                    decimal(child(lineTax, CBC, "TaxAmount"), prefix + "vatAmount")));
        }
        return lines;
    }

    private static String partyTaxId(Element partyWrapper) {
        Element party = child(partyWrapper, CAC, "Party");
        return text(child(child(party, CAC, "PartyIdentification"), CBC, "ID"));
    }

    private Document readDocument(byte[] xml) {
        try {
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(null);
            return builder.parse(new ByteArrayInputStream(xml));
        } catch (SAXException e) {
            throw new InvoiceParseException("The uploaded file is not well-formed XML: " + e.getMessage(), e);
        } catch (ParserConfigurationException | IOException e) {
            throw new InvoiceParseException("The uploaded file could not be read", e);
        }
    }

    /** XXE-safe: DOCTYPE declarations, external entities and XInclude are all refused. */
    private static DocumentBuilderFactory secureFactory() {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setFeature("http://xml.org/sax/features/external-general-entities", false);
            f.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            f.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            f.setXIncludeAware(false);
            f.setExpandEntityReferences(false);
            return f;
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException("XML parser does not support secure processing", e);
        }
    }

    private static Element child(Element parent, String ns, String localName) {
        if (parent == null) {
            return null;
        }
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element e && localName.equals(e.getLocalName()) && ns.equals(e.getNamespaceURI())) {
                return e;
            }
        }
        return null;
    }

    private static List<Element> children(Element parent, String ns, String localName) {
        List<Element> result = new ArrayList<>();
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element e && localName.equals(e.getLocalName()) && ns.equals(e.getNamespaceURI())) {
                result.add(e);
            }
        }
        return result;
    }

    private static String text(Element element) {
        if (element == null) {
            return null;
        }
        String value = element.getTextContent().strip();
        return value.isEmpty() ? null : value;
    }

    private static BigDecimal decimal(Element element, String field) {
        String value = text(element);
        if (value == null) {
            return null;
        }
        BigDecimal number;
        try {
            number = new BigDecimal(value);
        } catch (NumberFormatException e) {
            throw new InvoiceParseException("Field '" + field + "' is not a valid decimal number: " + value);
        }
        if (number.precision() - number.scale() > MAX_INTEGER_DIGITS || number.scale() > MAX_FRACTION_DIGITS) {
            throw new InvoiceParseException("Field '" + field + "' is out of range: " + value);
        }
        return number;
    }

    private static LocalDate date(Element element, String field) {
        String value = text(element);
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new InvoiceParseException("Field '" + field + "' is not a valid date (yyyy-MM-dd): " + value);
        }
    }
}
