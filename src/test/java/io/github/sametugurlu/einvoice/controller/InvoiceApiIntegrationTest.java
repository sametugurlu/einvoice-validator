package io.github.sametugurlu.einvoice.controller;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.sametugurlu.einvoice.TestcontainersConfiguration;
import io.github.sametugurlu.einvoice.entity.ValidationStatus;
import io.github.sametugurlu.einvoice.repository.InvoiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/** End-to-end tests: real HTTP, real parser and rules, PostgreSQL in a Testcontainer. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class InvoiceApiIntegrationTest {

    @Autowired
    private TestRestTemplate http;

    @Autowired
    private InvoiceRepository repository;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    @Test
    void validInvoiceIsStoredAndCanBeFetched() throws IOException {
        ResponseEntity<JsonNode> created = upload(invoice("INT-VALID-1"));

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode report = created.getBody();
        assertThat(report.get("status").asText()).isEqualTo("VALID");
        assertThat(report.get("errors")).isEmpty();
        assertThat(created.getHeaders().getLocation()).isNotNull();

        ResponseEntity<JsonNode> fetched = http.getForEntity(created.getHeaders().getLocation(), JsonNode.class);
        assertThat(fetched.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode details = fetched.getBody();
        assertThat(details.get("invoiceNumber").asText()).isEqualTo("INT-VALID-1");
        assertThat(details.get("sellerTaxId").asText()).isEqualTo("1234567890");
        assertThat(details.get("grandTotal").decimalValue()).isEqualByComparingTo("341.00");
        assertThat(details.get("lines")).hasSize(2);
        assertThat(details.get("validation").get("status").asText()).isEqualTo("VALID");
    }

    @Test
    void invoiceBreakingSeveralRulesIsStoredAsInvalidWithEveryError() throws IOException {
        String xml = invoice("INT-INVALID-1")
                .replace(">1234567890<", ">1234567891<")                 // bad VKN checksum
                .replace("<cbc:Percent>1</cbc:Percent>", "<cbc:Percent>18</cbc:Percent>"); // rate not allowed

        JsonNode report = upload(xml).getBody();

        assertThat(report.get("status").asText()).isEqualTo("INVALID");
        assertThat(codes(report)).containsExactly("INVALID_VKN", "INVALID_VAT_RATE", "LINE_VAT_MISMATCH");
        assertThat(report.get("errors").get(2).get("field").asText()).isEqualTo("lines[2].vatAmount");
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void invoiceWithMissingFieldsIsStoredAsInvalid() {
        String xml = """
                <Invoice xmlns="urn:oasis:names:specification:ubl:schema:xsd:Invoice-2"
                         xmlns:cbc="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2">
                    <cbc:ID>INT-EMPTY-1</cbc:ID>
                </Invoice>
                """;

        JsonNode report = upload(xml).getBody();

        assertThat(report.get("status").asText()).isEqualTo("INVALID");
        assertThat(codes(report)).containsOnly("REQUIRED_FIELD_MISSING");
        assertThat(report.get("errorCount").asInt()).isEqualTo(8);
    }

    @Test
    void secondUploadOfSameNumberIsDuplicate() throws IOException {
        upload(invoice("INT-DUP-1"));

        JsonNode second = upload(invoice("INT-DUP-1")).getBody();

        assertThat(second.get("status").asText()).isEqualTo("INVALID");
        assertThat(codes(second)).containsExactly("DUPLICATE_INVOICE_NUMBER");
        assertThat(repository.count()).isEqualTo(2);
    }

    @Test
    void concurrentUploadsOfSameNumberProduceExactlyOneValidInvoice() throws Exception {
        String xml = invoice("INT-RACE-1");
        Callable<String> task = () -> upload(xml).getBody().get("status").asText();

        List<String> statuses = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
            List<Future<String>> results = pool.invokeAll(List.of(task, task, task, task));
            for (Future<String> result : results) {
                statuses.add(result.get());
            }
        }

        assertThat(statuses).containsOnlyOnce("VALID");
        assertThat(statuses).filteredOn("INVALID"::equals).hasSize(3);
    }

    @Test
    void malformedXmlIsRejectedAndNotStored() {
        ResponseEntity<JsonNode> response = upload("<Invoice><broken></Invoice>");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getHeaders().getContentType().toString()).isEqualTo("application/problem+json");
        assertThat(response.getBody().get("title").asText()).isEqualTo("Unreadable invoice document");
        assertThat(repository.count()).isZero();
    }

    @Test
    void fileOverOneMegabyteIsRejected() {
        ResponseEntity<JsonNode> response = upload("<Invoice>" + "x".repeat(1_100_000) + "</Invoice>");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        assertThat(repository.count()).isZero();
    }

    @Test
    void listFiltersByStatusAndPaginatesNewestFirst() throws IOException {
        upload(invoice("INT-LIST-1"));
        upload(invoice("INT-LIST-2").replace(">1234567890<", ">0000000000<"));
        upload(invoice("INT-LIST-3").replace(">1234567890<", ">0000000000<"));

        JsonNode invalid = http.getForObject("/api/invoices?status=INVALID&page=0&size=1", JsonNode.class);
        assertThat(invalid.get("totalElements").asLong()).isEqualTo(2);
        assertThat(invalid.get("totalPages").asInt()).isEqualTo(2);
        assertThat(invalid.get("content")).hasSize(1);
        JsonNode newest = invalid.get("content").get(0);
        assertThat(newest.get("invoiceNumber").asText()).isEqualTo("INT-LIST-3");
        assertThat(newest.get("errorCount").asInt()).isEqualTo(1);

        JsonNode all = http.getForObject("/api/invoices", JsonNode.class);
        assertThat(all.get("totalElements").asLong()).isEqualTo(3);
        assertThat(all.get("size").asInt()).isEqualTo(20);

        JsonNode valid = http.getForObject("/api/invoices?status=" + ValidationStatus.VALID, JsonNode.class);
        assertThat(valid.get("content").get(0).get("invoiceNumber").asText()).isEqualTo("INT-LIST-1");
    }

    @Test
    void unknownInvoiceIs404ProblemDetail() {
        ResponseEntity<JsonNode> response = http.getForEntity("/api/invoices/" + UUID.randomUUID(), JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().get("status").asInt()).isEqualTo(404);
    }

    @Test
    void healthAndApiDocsAreUp() {
        assertThat(http.getForObject("/actuator/health", JsonNode.class).get("status").asText()).isEqualTo("UP");
        assertThat(http.getForEntity("/v3/api-docs", String.class).getBody()).contains("/api/invoices/validate");
    }

    private ResponseEntity<JsonNode> upload(String xml) {
        ByteArrayResource file = new ByteArrayResource(xml.getBytes(StandardCharsets.UTF_8)) {
            @Override
            public String getFilename() {
                return "invoice.xml";
            }
        };
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", file);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        return http.postForEntity("/api/invoices/validate", new HttpEntity<>(body, headers), JsonNode.class);
    }

    private static String invoice(String number) throws IOException {
        try (InputStream in = InvoiceApiIntegrationTest.class.getResourceAsStream("/xml/full-invoice.xml")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("TST2026000000001", number);
        }
    }

    private static List<String> codes(JsonNode report) {
        List<String> codes = new ArrayList<>();
        report.get("errors").forEach(e -> codes.add(e.get("code").asText()));
        return codes;
    }
}
