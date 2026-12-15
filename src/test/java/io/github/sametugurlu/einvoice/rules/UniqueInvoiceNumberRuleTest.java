package io.github.sametugurlu.einvoice.rules;

import io.github.sametugurlu.einvoice.model.ErrorCode;
import io.github.sametugurlu.einvoice.repository.InvoiceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static io.github.sametugurlu.einvoice.rules.InvoiceFixtures.validInvoice;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UniqueInvoiceNumberRuleTest {

    @Mock
    private InvoiceRepository repository;

    @InjectMocks
    private UniqueInvoiceNumberRule rule;

    @Test
    void newNumberPasses() {
        when(repository.existsByInvoiceNumber("NEW-1")).thenReturn(false);

        assertThat(rule.validate(validInvoice().invoiceNumber("NEW-1").build())).isEmpty();
    }

    @Test
    void existingNumberFails() {
        when(repository.existsByInvoiceNumber("DUP-1")).thenReturn(true);

        assertThat(rule.validate(validInvoice().invoiceNumber("DUP-1").build()))
                .singleElement()
                .satisfies(e -> {
                    assertThat(e.code()).isEqualTo(ErrorCode.DUPLICATE_INVOICE_NUMBER);
                    assertThat(e.field()).isEqualTo("invoiceNumber");
                    assertThat(e.message()).contains("DUP-1");
                });
    }

    @Test
    void missingNumberIsNotLookedUp() {
        assertThat(rule.validate(validInvoice().invoiceNumber(null).build())).isEmpty();
        verify(repository, never()).existsByInvoiceNumber(any());
    }
}
