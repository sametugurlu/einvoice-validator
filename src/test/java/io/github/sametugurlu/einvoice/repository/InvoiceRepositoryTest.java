package io.github.sametugurlu.einvoice.repository;

import io.github.sametugurlu.einvoice.TestcontainersConfiguration;
import io.github.sametugurlu.einvoice.entity.Invoice;
import io.github.sametugurlu.einvoice.entity.InvoiceLine;
import io.github.sametugurlu.einvoice.entity.ValidationErrorEntity;
import io.github.sametugurlu.einvoice.entity.ValidationStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class InvoiceRepositoryTest {

    @Autowired
    private InvoiceRepository repository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void savesInvoiceWithLinesAndErrors() {
        Invoice invoice = invoice("INV-1", ValidationStatus.INVALID);
        InvoiceLine line = new InvoiceLine();
        line.setLineNumber(1);
        line.setQuantity(new BigDecimal("2"));
        line.setUnitPrice(new BigDecimal("50.00"));
        invoice.addLine(line);
        invoice.addError(new ValidationErrorEntity("CODE_A", "field.a", "first"));
        invoice.addError(new ValidationErrorEntity("CODE_B", null, "second"));

        Invoice saved = repository.saveAndFlush(invoice);
        entityManager.clear();

        Invoice loaded = repository.findById(saved.getId()).orElseThrow();
        assertThat(loaded.getLines()).hasSize(1);
        assertThat(loaded.getErrors()).extracting(ValidationErrorEntity::getCode)
                .containsExactly("CODE_A", "CODE_B");
    }

    @Test
    void existsByInvoiceNumber() {
        repository.saveAndFlush(invoice("INV-EXISTS", ValidationStatus.VALID));

        assertThat(repository.existsByInvoiceNumber("INV-EXISTS")).isTrue();
        assertThat(repository.existsByInvoiceNumber("INV-MISSING")).isFalse();
    }

    @Test
    void findsByStatus() {
        repository.saveAndFlush(invoice("INV-V", ValidationStatus.VALID));
        repository.saveAndFlush(invoice("INV-I", ValidationStatus.INVALID));

        assertThat(repository.findAllByStatus(ValidationStatus.INVALID, PageRequest.of(0, 10)))
                .extracting(Invoice::getInvoiceNumber)
                .containsExactly("INV-I");
    }

    @Test
    void errorCountIsComputedByTheDatabase() {
        Invoice invoice = invoice("INV-COUNT", ValidationStatus.INVALID);
        invoice.addError(new ValidationErrorEntity("A", null, "a"));
        invoice.addError(new ValidationErrorEntity("B", null, "b"));
        Invoice saved = repository.saveAndFlush(invoice);
        entityManager.clear();

        assertThat(repository.findById(saved.getId()).orElseThrow().getErrorCount()).isEqualTo(2);
    }

    @Test
    void locksInvoiceNumberForTheTransaction() {
        assertThat(repository.lockInvoiceNumber("INV-LOCK")).isEqualTo(1);
    }

    private static Invoice invoice(String number, ValidationStatus status) {
        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber(number);
        invoice.setIssueDate(LocalDate.of(2026, 1, 15));
        invoice.setStatus(status);
        invoice.setRawXml("<Invoice/>");
        invoice.setCreatedAt(Instant.now());
        return invoice;
    }
}
