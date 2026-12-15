package io.github.sametugurlu.einvoice.repository;

import io.github.sametugurlu.einvoice.entity.Invoice;
import io.github.sametugurlu.einvoice.entity.ValidationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {

    boolean existsByInvoiceNumber(String invoiceNumber);

    Page<Invoice> findAllByStatus(ValidationStatus status, Pageable pageable);

    /**
     * Takes a PostgreSQL advisory lock on the invoice number until the current transaction ends,
     * so two concurrent uploads of the same number cannot both pass the duplicate check.
     */
    @Query(value = "SELECT 1 FROM (SELECT pg_advisory_xact_lock(hashtext(:invoiceNumber))) AS invoice_lock",
            nativeQuery = true)
    Integer lockInvoiceNumber(@Param("invoiceNumber") String invoiceNumber);
}
