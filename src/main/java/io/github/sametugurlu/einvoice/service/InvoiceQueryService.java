package io.github.sametugurlu.einvoice.service;

import io.github.sametugurlu.einvoice.dto.InvoiceDetails;
import io.github.sametugurlu.einvoice.dto.InvoiceSummary;
import io.github.sametugurlu.einvoice.dto.PageResponse;
import io.github.sametugurlu.einvoice.entity.Invoice;
import io.github.sametugurlu.einvoice.entity.ValidationStatus;
import io.github.sametugurlu.einvoice.exception.InvoiceNotFoundException;
import io.github.sametugurlu.einvoice.repository.InvoiceRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class InvoiceQueryService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt");

    private final InvoiceRepository invoiceRepository;

    public InvoiceQueryService(InvoiceRepository invoiceRepository) {
        this.invoiceRepository = invoiceRepository;
    }

    public InvoiceDetails getById(UUID id) {
        return invoiceRepository.findById(id)
                .map(InvoiceMapper::toDetails)
                .orElseThrow(() -> new InvoiceNotFoundException(id));
    }

    /** Lists invoices newest first, optionally only those with the given status. */
    public PageResponse<InvoiceSummary> list(ValidationStatus status, int page, int size) {
        PageRequest pageRequest = PageRequest.of(page, size, NEWEST_FIRST);
        Page<Invoice> result = status == null
                ? invoiceRepository.findAll(pageRequest)
                : invoiceRepository.findAllByStatus(status, pageRequest);
        return PageResponse.of(result, InvoiceMapper::toSummary);
    }
}
