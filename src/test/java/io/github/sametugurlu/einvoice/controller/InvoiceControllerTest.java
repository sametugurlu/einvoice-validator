package io.github.sametugurlu.einvoice.controller;

import io.github.sametugurlu.einvoice.dto.InvoiceSummary;
import io.github.sametugurlu.einvoice.dto.PageResponse;
import io.github.sametugurlu.einvoice.dto.ValidationErrorDto;
import io.github.sametugurlu.einvoice.dto.ValidationReport;
import io.github.sametugurlu.einvoice.entity.ValidationStatus;
import io.github.sametugurlu.einvoice.exception.InvoiceNotFoundException;
import io.github.sametugurlu.einvoice.exception.InvoiceParseException;
import io.github.sametugurlu.einvoice.service.InvoiceQueryService;
import io.github.sametugurlu.einvoice.service.InvoiceValidationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InvoiceController.class)
class InvoiceControllerTest {

    private static final MockMultipartFile FILE =
            new MockMultipartFile("file", "invoice.xml", "application/xml", "<Invoice/>".getBytes());

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private InvoiceValidationService validationService;

    @MockitoBean
    private InvoiceQueryService queryService;

    @Test
    void validateReturnsCreatedReportWithLocation() throws Exception {
        UUID id = UUID.randomUUID();
        when(validationService.validate(any())).thenReturn(new ValidationReport(id, "INV-1",
                ValidationStatus.INVALID, 1,
                List.of(new ValidationErrorDto("INVALID_VKN", "sellerTaxId", "bad")), Instant.now()));

        mvc.perform(multipart("/api/invoices/validate").file(FILE))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/invoices/" + id))
                .andExpect(jsonPath("$.status").value("INVALID"))
                .andExpect(jsonPath("$.errors[0].code").value("INVALID_VKN"))
                .andExpect(jsonPath("$.errors[0].field").value("sellerTaxId"));
    }

    @Test
    void unreadableDocumentIsProblemDetail400() throws Exception {
        when(validationService.validate(any())).thenThrow(new InvoiceParseException("not well-formed"));

        mvc.perform(multipart("/api/invoices/validate").file(FILE))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(jsonPath("$.title").value("Unreadable invoice document"))
                .andExpect(jsonPath("$.detail").value("not well-formed"))
                .andExpect(jsonPath("$.instance").value("/api/invoices/validate"));
    }

    @Test
    void missingFilePartIs400() throws Exception {
        mvc.perform(multipart("/api/invoices/validate"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType("application/problem+json"));
        verifyNoInteractions(validationService);
    }

    @Test
    void unknownInvoiceIs404() throws Exception {
        UUID id = UUID.randomUUID();
        when(queryService.getById(id)).thenThrow(new InvoiceNotFoundException(id));

        mvc.perform(get("/api/invoices/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Invoice not found"));
    }

    @Test
    void malformedIdIs400() throws Exception {
        mvc.perform(get("/api/invoices/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType("application/problem+json"));
    }

    @Test
    void listPassesFilterAndPaging() throws Exception {
        when(queryService.list(ValidationStatus.INVALID, 2, 5))
                .thenReturn(new PageResponse<InvoiceSummary>(List.of(), 2, 5, 10, 2));

        mvc.perform(get("/api/invoices").param("status", "INVALID").param("page", "2").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.totalElements").value(10));
    }

    @Test
    void unknownStatusIs400() throws Exception {
        mvc.perform(get("/api/invoices").param("status", "MAYBE"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void pageSizeAboveLimitIs400() throws Exception {
        mvc.perform(get("/api/invoices").param("size", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType("application/problem+json"));
        verifyNoInteractions(queryService);
    }

    @Test
    void unexpectedErrorIs500WithoutInternals() throws Exception {
        when(queryService.list(any(), any(Integer.class), any(Integer.class)))
                .thenThrow(new IllegalStateException("database password is hunter2"));

        mvc.perform(get("/api/invoices"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred"));
    }
}
