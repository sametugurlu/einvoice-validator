package io.github.sametugurlu.einvoice.controller;

import io.github.sametugurlu.einvoice.TestcontainersConfiguration;
import io.github.sametugurlu.einvoice.repository.InvoiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Keeps the files in samples/ (and the README examples built from them) honest. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SampleInvoicesIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private InvoiceRepository repository;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "valid-invoice.xml        | VALID   | ",
            "invalid-tax-id.xml       | INVALID | INVALID_VKN,INVALID_TCKN",
            "invalid-totals.xml       | INVALID | LINE_TOTAL_MISMATCH,TOTAL_NET_MISMATCH,TOTAL_VAT_MISMATCH,GRAND_TOTAL_MISMATCH",
            "invalid-vat-and-date.xml | INVALID | INVALID_VAT_RATE,ISSUE_DATE_IN_FUTURE"
    })
    void sampleProducesDocumentedResult(String file, String expectedStatus, String expectedCodes) throws Exception {
        byte[] xml = Files.readAllBytes(Path.of("samples", file));
        Object[] codes = expectedCodes == null ? new Object[0]
                : Arrays.stream(expectedCodes.split(",")).map(String::trim).toArray();

        mvc.perform(multipart("/api/invoices/validate")
                        .file(new MockMultipartFile("file", file, "application/xml", xml)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(codes.length == 0
                        ? jsonPath("$.errors", empty())
                        : jsonPath("$.errors[*].code", contains(codes)));
    }
}
