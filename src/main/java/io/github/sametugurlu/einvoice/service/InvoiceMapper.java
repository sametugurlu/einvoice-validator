package io.github.sametugurlu.einvoice.service;

import io.github.sametugurlu.einvoice.dto.InvoiceDetails;
import io.github.sametugurlu.einvoice.dto.InvoiceLineDto;
import io.github.sametugurlu.einvoice.dto.InvoiceSummary;
import io.github.sametugurlu.einvoice.dto.ValidationErrorDto;
import io.github.sametugurlu.einvoice.dto.ValidationReport;
import io.github.sametugurlu.einvoice.entity.Invoice;
import io.github.sametugurlu.einvoice.entity.InvoiceLine;
import io.github.sametugurlu.einvoice.entity.ValidationErrorEntity;
import io.github.sametugurlu.einvoice.model.ParsedInvoice;
import io.github.sametugurlu.einvoice.model.ParsedLine;
import io.github.sametugurlu.einvoice.model.ValidationError;

import java.util.List;

/** Converts between the parsed model, entities and API DTOs. */
final class InvoiceMapper {

    private InvoiceMapper() {
    }

    static Invoice toEntity(ParsedInvoice parsed, List<ValidationError> errors) {
        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber(parsed.invoiceNumber());
        invoice.setIssueDate(parsed.issueDate());
        invoice.setSellerTaxId(parsed.sellerTaxId());
        invoice.setBuyerTaxId(parsed.buyerTaxId());
        invoice.setCurrency(parsed.currency());
        invoice.setNetTotal(parsed.netTotal());
        invoice.setVatTotal(parsed.vatTotal());
        invoice.setGrandTotal(parsed.grandTotal());
        for (ParsedLine p : parsed.lines()) {
            InvoiceLine line = new InvoiceLine();
            line.setLineNumber(p.lineNumber());
            line.setDescription(p.description());
            line.setQuantity(p.quantity());
            line.setUnitPrice(p.unitPrice());
            line.setLineTotal(p.lineTotal());
            line.setVatRate(p.vatRate());
            line.setVatAmount(p.vatAmount());
            invoice.addLine(line);
        }
        for (ValidationError e : errors) {
            invoice.addError(new ValidationErrorEntity(e.code().name(), e.field(), e.message()));
        }
        return invoice;
    }

    static ValidationReport toReport(Invoice invoice) {
        List<ValidationErrorDto> errors = errors(invoice);
        return new ValidationReport(invoice.getId(), invoice.getInvoiceNumber(), invoice.getStatus(),
                errors.size(), errors, invoice.getCreatedAt());
    }

    static InvoiceDetails toDetails(Invoice invoice) {
        List<InvoiceLineDto> lines = invoice.getLines().stream()
                .map(l -> new InvoiceLineDto(l.getLineNumber(), l.getDescription(), l.getQuantity(),
                        l.getUnitPrice(), l.getLineTotal(), l.getVatRate(), l.getVatAmount()))
                .toList();
        return new InvoiceDetails(invoice.getId(), invoice.getInvoiceNumber(), invoice.getIssueDate(),
                invoice.getSellerTaxId(), invoice.getBuyerTaxId(), invoice.getCurrency(),
                invoice.getNetTotal(), invoice.getVatTotal(), invoice.getGrandTotal(), lines,
                new InvoiceDetails.ValidationResult(invoice.getStatus(), errors(invoice), invoice.getCreatedAt()));
    }

    static InvoiceSummary toSummary(Invoice invoice) {
        return new InvoiceSummary(invoice.getId(), invoice.getInvoiceNumber(), invoice.getIssueDate(),
                invoice.getSellerTaxId(), invoice.getBuyerTaxId(), invoice.getGrandTotal(), invoice.getCurrency(),
                invoice.getStatus(), invoice.getErrorCount(), invoice.getCreatedAt());
    }

    private static List<ValidationErrorDto> errors(Invoice invoice) {
        return invoice.getErrors().stream()
                .map((ValidationErrorEntity e) -> new ValidationErrorDto(e.getCode(), e.getField(), e.getMessage()))
                .toList();
    }
}
