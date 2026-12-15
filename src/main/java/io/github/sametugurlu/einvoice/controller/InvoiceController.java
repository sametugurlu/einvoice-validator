package io.github.sametugurlu.einvoice.controller;

import io.github.sametugurlu.einvoice.dto.InvoiceDetails;
import io.github.sametugurlu.einvoice.dto.InvoiceSummary;
import io.github.sametugurlu.einvoice.dto.PageResponse;
import io.github.sametugurlu.einvoice.dto.ValidationReport;
import io.github.sametugurlu.einvoice.entity.ValidationStatus;
import io.github.sametugurlu.einvoice.service.InvoiceQueryService;
import io.github.sametugurlu.einvoice.service.InvoiceValidationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/invoices")
@Tag(name = "Invoices", description = "Validate e-invoices and look up stored results")
public class InvoiceController {

    private final InvoiceValidationService validationService;
    private final InvoiceQueryService queryService;

    public InvoiceController(InvoiceValidationService validationService, InvoiceQueryService queryService) {
        this.validationService = validationService;
        this.queryService = queryService;
    }

    @PostMapping(path = "/validate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Validate an XML invoice",
            description = "Parses the uploaded UBL-TR invoice, runs every validation rule, stores the invoice "
                    + "and returns the validation report. An invoice that fails rules is still stored, as INVALID.")
    @ApiResponse(responseCode = "201", description = "Invoice validated and stored (status VALID or INVALID)")
    @ApiResponse(responseCode = "400", description = "File missing, empty, or not a readable invoice")
    @ApiResponse(responseCode = "413", description = "File larger than 1 MB")
    public ResponseEntity<ValidationReport> validate(
            @Parameter(description = "UBL-TR invoice XML") @RequestPart("file") MultipartFile file) throws IOException {
        ValidationReport report = validationService.validate(file.getBytes());
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/invoices/{id}").buildAndExpand(report.id()).toUri();
        return ResponseEntity.created(location).body(report);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a stored invoice with its validation result")
    @ApiResponse(responseCode = "200", description = "Invoice found")
    @ApiResponse(responseCode = "404", description = "No invoice with this id")
    public InvoiceDetails get(@PathVariable UUID id) {
        return queryService.getById(id);
    }

    @GetMapping
    @Operation(summary = "List invoices, newest first, optionally filtered by status")
    public PageResponse<InvoiceSummary> list(
            @RequestParam(required = false) ValidationStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return queryService.list(status, page, size);
    }
}
