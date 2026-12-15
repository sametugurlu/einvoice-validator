package io.github.sametugurlu.einvoice.service;

import io.github.sametugurlu.einvoice.dto.ValidationReport;
import io.github.sametugurlu.einvoice.entity.Invoice;
import io.github.sametugurlu.einvoice.entity.ValidationStatus;
import io.github.sametugurlu.einvoice.model.ParsedInvoice;
import io.github.sametugurlu.einvoice.model.ValidationError;
import io.github.sametugurlu.einvoice.parser.UblInvoiceParser;
import io.github.sametugurlu.einvoice.repository.InvoiceRepository;
import io.github.sametugurlu.einvoice.rules.ValidationRule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Parses an uploaded invoice, runs every validation rule, and stores the invoice with its result. */
@Service
public class InvoiceValidationService {

    private static final Logger log = LoggerFactory.getLogger(InvoiceValidationService.class);

    private final UblInvoiceParser parser;
    private final List<ValidationRule> rules;
    private final InvoiceRepository invoiceRepository;
    private final Clock clock;

    public InvoiceValidationService(UblInvoiceParser parser, List<ValidationRule> rules,
                                    InvoiceRepository invoiceRepository, Clock clock) {
        this.parser = parser;
        this.rules = List.copyOf(rules);
        this.invoiceRepository = invoiceRepository;
        this.clock = clock;
    }

    @Transactional
    public ValidationReport validate(byte[] xml) {
        ParsedInvoice parsed = parser.parse(xml);

        if (parsed.invoiceNumber() != null) {
            invoiceRepository.lockInvoiceNumber(parsed.invoiceNumber());
        }
        List<ValidationError> errors = rules.stream()
                .flatMap(rule -> rule.validate(parsed).stream())
                .toList();

        Invoice invoice = InvoiceMapper.toEntity(parsed, errors);
        invoice.setStatus(errors.isEmpty() ? ValidationStatus.VALID : ValidationStatus.INVALID);
        invoice.setRawXml(new String(xml, StandardCharsets.UTF_8));
        // Millisecond precision, so the report shows the same timestamp that is stored
        invoice.setCreatedAt(Instant.now(clock).truncatedTo(ChronoUnit.MILLIS));
        Invoice saved = invoiceRepository.save(invoice);

        log.info("Validated invoice {} ({}): {} with {} error(s)",
                saved.getId(), saved.getInvoiceNumber(), saved.getStatus(), errors.size());
        return InvoiceMapper.toReport(saved);
    }
}
