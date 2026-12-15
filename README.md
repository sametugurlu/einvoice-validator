# einvoice-validator

[![CI](https://github.com/sametugurlu/einvoice-validator/actions/workflows/ci.yml/badge.svg)](https://github.com/sametugurlu/einvoice-validator/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-blue)
![Spring Boot 3.5](https://img.shields.io/badge/Spring%20Boot-3.5-brightgreen)

A REST API that validates Turkish e-invoices (simplified UBL-TR XML) against business and tax rules, stores every invoice with its result in PostgreSQL, and returns a clear validation report.

## The problem

In Turkey, e-invoices (e-Fatura / e-Arşiv) are XML documents in the UBL-TR format. Before an invoice goes to the tax authority (GİB), the software that produces it has to make sure it is correct: the tax IDs are real, the arithmetic adds up, the VAT rates are legal, and the invoice number has not been used before. If an invoice is rejected later, it has to be corrected and sent again, which costs time and money.

This service runs those checks before submission. Upload an invoice and you get one report back that lists **every** problem, each with a machine-readable code, the exact field (down to the line), and a readable message. Every result is stored, so you can look up an invoice later or list all invalid ones.

## Architecture

```mermaid
flowchart LR
    client([Client]) -- "POST multipart XML" --> controller[InvoiceController]
    client -- "GET by id / list" --> controller
    controller --> validation[InvoiceValidationService]
    controller --> query[InvoiceQueryService]
    validation --> parser[UblInvoiceParser<br/>XXE-safe DOM]
    validation --> rules["ValidationRule x 8<br/>(one class per rule)"]
    validation --> repo[InvoiceRepository<br/>Spring Data JPA]
    query --> repo
    rules -. "duplicate check" .-> repo
    repo --> db[(PostgreSQL<br/>Flyway migrations)]
    controller -. "errors" .-> handler[GlobalExceptionHandler<br/>ProblemDetail]
```

Upload flow:

1. **Parse.** `UblInvoiceParser` reads the XML into a `ParsedInvoice`. A file that cannot be read as an invoice (not XML, wrong root element, a DOCTYPE, a non-numeric amount) is rejected with `400` and not stored. A missing element just becomes `null`.
2. **Validate.** Every `ValidationRule` bean runs and all errors are collected. Rules run in a fixed `@Order`, so reports are deterministic.
3. **Store.** The invoice, its lines, its errors and the raw XML are saved. The status is `VALID` if there are no errors, `INVALID` otherwise.
4. **Report.** The response is `201 Created` with a `Location` header and the validation report.

Package layout (`io.github.sametugurlu.einvoice`):

| Package | Contents |
|---|---|
| `controller` | REST endpoints |
| `service` | Validation and query services, entity/DTO mapping |
| `parser` | UBL-TR XML parser |
| `rules` | `ValidationRule` interface, the 8 rules, VKN/TCKN checksums |
| `model` | Parsed invoice, `ValidationError`, `ErrorCode` |
| `repository` | Spring Data JPA repository |
| `entity` | JPA entities |
| `dto` | API request and response records |
| `exception` | Exceptions and the global `ProblemDetail` handler |
| `config` | Clock (Europe/Istanbul) and OpenAPI configuration |

## Validation rules

| # | Rule | Error code(s) |
|---|---|---|
| 1 | Required fields exist: invoice number, issue date, seller and buyer tax IDs, currency, at least one line (each with quantity, unit price, line total, VAT rate, VAT amount), net/VAT/grand totals | `REQUIRED_FIELD_MISSING` |
| 2 | Seller and buyer tax IDs are a 10-digit **VKN** or an 11-digit **TCKN**, and pass the official checksum | `INVALID_TAX_ID_FORMAT`, `INVALID_VKN`, `INVALID_TCKN` |
| 3 | Each line total = quantity x unit price (±0.01) | `LINE_TOTAL_MISMATCH` |
| 4 | VAT rate is one of the Turkish rates 0, 1, 10, 20 percent | `INVALID_VAT_RATE` |
| 5 | Each line's VAT amount = line total x VAT rate, rounded half-up to 2 decimals (±0.01) | `LINE_VAT_MISMATCH` |
| 6 | Net total = sum of line totals, VAT total = sum of line VAT amounts, grand total = both added (±0.01) | `TOTAL_NET_MISMATCH`, `TOTAL_VAT_MISMATCH`, `GRAND_TOTAL_MISMATCH` |
| 7 | Issue date is not in the future (Europe/Istanbul date) | `ISSUE_DATE_IN_FUTURE` |
| 8 | Invoice number has not been submitted before | `DUPLICATE_INVOICE_NUMBER` |

A rule only checks what it is about. If the values it needs are missing, it stays silent and rule 1 reports them, so each problem appears exactly once.

**Adding a rule** takes one class:

```java
@Component
@Order(90)
public class CurrencyRule implements ValidationRule {
    @Override
    public List<ValidationError> validate(ParsedInvoice invoice) {
        // return an empty list when the invoice passes
    }
}
```

Spring picks it up automatically; nothing else needs to change.

## Input format

The service reads a simplified UBL-TR invoice. Only these elements are used; anything else is ignored.

| Field | XML path (under `Invoice`) |
|---|---|
| Invoice number | `cbc:ID` |
| Issue date | `cbc:IssueDate` (`yyyy-MM-dd`) |
| Currency | `cbc:DocumentCurrencyCode` |
| Seller / buyer tax ID | `cac:AccountingSupplierParty` / `cac:AccountingCustomerParty` → `cac:Party/cac:PartyIdentification/cbc:ID` |
| VAT total | `cac:TaxTotal/cbc:TaxAmount` |
| Net total | `cac:LegalMonetaryTotal/cbc:LineExtensionAmount` |
| Grand total | `cac:LegalMonetaryTotal/cbc:TaxInclusiveAmount` |
| Line quantity | `cac:InvoiceLine/cbc:InvoicedQuantity` |
| Line unit price | `cac:InvoiceLine/cac:Price/cbc:PriceAmount` |
| Line total | `cac:InvoiceLine/cbc:LineExtensionAmount` |
| Line VAT rate | `cac:InvoiceLine/cac:TaxTotal/cac:TaxSubtotal/cbc:Percent` |
| Line VAT amount | `cac:InvoiceLine/cac:TaxTotal/cbc:TaxAmount` |

See [`samples/valid-invoice.xml`](samples/valid-invoice.xml) for a complete example.

## Running with Docker

Requirements: Docker with Docker Compose.

```bash
docker compose up --build
```

This builds the app image and starts it together with PostgreSQL 16. Flyway creates the schema on startup.

- API: http://localhost:8080/api/invoices
- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health

Stop everything and delete the database volume:

```bash
docker compose down -v
```

To run the app outside Docker, start a PostgreSQL database and set `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` (the defaults are `jdbc:postgresql://localhost:5432/einvoice`, `einvoice`, `einvoice`), then run `./mvnw spring-boot:run`.

## API

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/invoices/validate` | Upload an XML invoice (multipart field `file`, max 1 MB). Returns `201` with the report. |
| `GET` | `/api/invoices/{id}` | A stored invoice with its lines and validation result |
| `GET` | `/api/invoices?status=INVALID&page=0&size=20` | List invoices, newest first. `status` is optional; `size` is 1 to 100. |

### Examples with the sample invoices

The [`samples/`](samples) folder has one valid invoice and three invalid ones. All names and numbers in them are fictional. The responses below are real output from the running service.

**Valid invoice**

```bash
curl -F "file=@samples/valid-invoice.xml" http://localhost:8080/api/invoices/validate
```

```json
{
  "id": "90a1939b-4078-4b85-81db-6fe10bcb8bb6",
  "invoiceNumber": "SMP2026000000001",
  "status": "VALID",
  "errorCount": 0,
  "errors": [],
  "validatedAt": "2026-12-15T11:20:37.188Z"
}
```

**Invalid tax IDs** (rule 2)

```bash
curl -F "file=@samples/invalid-tax-id.xml" http://localhost:8080/api/invoices/validate
```

```json
{
  "id": "b379c727-70c6-42d7-9c19-abd198b8d3c7",
  "invoiceNumber": "SMP2026000000002",
  "status": "INVALID",
  "errorCount": 2,
  "errors": [
    {
      "code": "INVALID_VKN",
      "field": "sellerTaxId",
      "message": "VKN 1234567891 fails the checksum"
    },
    {
      "code": "INVALID_TCKN",
      "field": "buyerTaxId",
      "message": "TCKN 12345678951 fails the checksum"
    }
  ],
  "validatedAt": "2026-12-15T11:20:37.241Z"
}
```

**Totals that don't add up** (rules 3 and 6)

```bash
curl -F "file=@samples/invalid-totals.xml" http://localhost:8080/api/invoices/validate
```

```json
{
  "id": "3073fa54-21e3-44aa-a610-9b9d2b6f66ef",
  "invoiceNumber": "SMP2026000000003",
  "status": "INVALID",
  "errorCount": 4,
  "errors": [
    {
      "code": "LINE_TOTAL_MISMATCH",
      "field": "lines[1].lineTotal",
      "message": "Line total 650.00 does not equal quantity x unit price (600.00)"
    },
    {
      "code": "TOTAL_NET_MISMATCH",
      "field": "netTotal",
      "message": "Net total 941.00 does not match the sum of the lines (991.00)"
    },
    {
      "code": "TOTAL_VAT_MISMATCH",
      "field": "vatTotal",
      "message": "VAT total 131.60 does not match the sum of the lines (141.60)"
    },
    {
      "code": "GRAND_TOTAL_MISMATCH",
      "field": "grandTotal",
      "message": "Grand total 1072.60 does not match the sum of the lines (1132.60)"
    }
  ],
  "validatedAt": "2026-12-15T11:20:37.263Z"
}
```

**Old 18% VAT rate and a future date** (rules 4 and 7)

```bash
curl -F "file=@samples/invalid-vat-and-date.xml" http://localhost:8080/api/invoices/validate
```

```json
{
  "id": "f925e491-3fd3-4dd0-9080-3f1e9ccf782c",
  "invoiceNumber": "SMP2026000000004",
  "status": "INVALID",
  "errorCount": 2,
  "errors": [
    {
      "code": "INVALID_VAT_RATE",
      "field": "lines[2].vatRate",
      "message": "VAT rate 18% is not allowed; use 0, 1, 10 or 20"
    },
    {
      "code": "ISSUE_DATE_IN_FUTURE",
      "field": "issueDate",
      "message": "Issue date 2099-01-15 is in the future (today is 2026-12-15)"
    }
  ],
  "validatedAt": "2026-12-15T11:20:37.283Z"
}
```

**Uploading the valid invoice again** (rule 8)

```json
{
  "id": "7ee2ea22-7b03-46ff-8899-bf9ceda26119",
  "invoiceNumber": "SMP2026000000001",
  "status": "INVALID",
  "errorCount": 1,
  "errors": [
    {
      "code": "DUPLICATE_INVOICE_NUMBER",
      "field": "invoiceNumber",
      "message": "Invoice number SMP2026000000001 has already been submitted"
    }
  ],
  "validatedAt": "2026-12-15T11:20:37.379Z"
}
```

**Get a stored invoice**

```bash
curl http://localhost:8080/api/invoices/90a1939b-4078-4b85-81db-6fe10bcb8bb6
```

```json
{
  "id": "90a1939b-4078-4b85-81db-6fe10bcb8bb6",
  "invoiceNumber": "SMP2026000000001",
  "issueDate": "2026-12-01",
  "sellerTaxId": "1234567890",
  "buyerTaxId": "9876543217",
  "currency": "TRY",
  "netTotal": 941.00,
  "vatTotal": 131.60,
  "grandTotal": 1072.60,
  "lines": [
    {
      "lineNumber": 1,
      "description": "Bulut sunucu kiralama (aylik)",
      "quantity": 5,
      "unitPrice": 120.00,
      "lineTotal": 600.00,
      "vatRate": 20,
      "vatAmount": 120.00
    }
  ],
  "validation": {
    "status": "VALID",
    "errors": [],
    "validatedAt": "2026-12-15T11:20:37.188Z"
  }
}
```

(Lines 2 and 3 are left out here to keep the example short.)

**List invalid invoices**

```bash
curl "http://localhost:8080/api/invoices?status=INVALID&page=0&size=2"
```

```json
{
  "content": [
    {
      "id": "f925e491-3fd3-4dd0-9080-3f1e9ccf782c",
      "invoiceNumber": "SMP2026000000004",
      "issueDate": "2099-01-15",
      "sellerTaxId": "1234567890",
      "buyerTaxId": "9876543217",
      "grandTotal": 1079.88,
      "currency": "TRY",
      "status": "INVALID",
      "errorCount": 2,
      "validatedAt": "2026-12-15T11:20:37.283Z"
    },
    {
      "id": "3073fa54-21e3-44aa-a610-9b9d2b6f66ef",
      "invoiceNumber": "SMP2026000000003",
      "issueDate": "2026-12-01",
      "sellerTaxId": "1234567890",
      "buyerTaxId": "9876543217",
      "grandTotal": 1072.60,
      "currency": "TRY",
      "status": "INVALID",
      "errorCount": 4,
      "validatedAt": "2026-12-15T11:20:37.263Z"
    }
  ],
  "page": 0,
  "size": 2,
  "totalElements": 3,
  "totalPages": 2
}
```

### Errors

Every error response is an [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) `ProblemDetail` (`application/problem+json`):

```json
{
  "type": "about:blank",
  "title": "Unreadable invoice document",
  "status": 400,
  "detail": "The uploaded file is not well-formed XML: Content is not allowed in prolog.",
  "instance": "/api/invoices/validate"
}
```

| Status | When |
|---|---|
| `400` | No `file` part, empty file, not well-formed XML, wrong root element, a DOCTYPE, a non-numeric or out-of-range amount, a bad date, a bad id, `status` or paging parameter |
| `404` | No invoice with that id |
| `413` | File larger than 1 MB |
| `500` | Unexpected error (details are logged, not returned) |

Note the difference: a document that **cannot be read** is rejected with `400` and not stored, while a readable invoice that **breaks rules** is stored and returned as `INVALID`.

## Running the tests

The integration tests start PostgreSQL with [Testcontainers](https://testcontainers.com), so Docker must be running.

```bash
./mvnw verify
```

This runs:

- **Unit tests** for every rule (valid, invalid and edge cases such as the exact tolerance boundary, rounding, the Istanbul date line and checksum special cases), the VKN/TCKN checksums, the parser (including XXE attempts) and both services (Mockito).
- **Web layer tests** (`@WebMvcTest`) for status codes and `ProblemDetail` responses.
- **Integration tests** over real HTTP against PostgreSQL: valid, invalid and duplicate uploads, four **concurrent** uploads of the same invoice number (exactly one ends up `VALID`), malformed and oversized files, filtering and pagination, and a check that each file in `samples/` gives its documented result.
- **A coverage gate.** JaCoCo fails the build if the `service` or `rules` package drops below 80% line or branch coverage. The report is written to `target/site/jacoco/index.html`.

No JDK installed? Run the same build in a container:

```bash
docker run --rm -v "$PWD":/workspace -w /workspace \
  -v /var/run/docker.sock:/var/run/docker.sock \
  -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal \
  maven:3.9-eclipse-temurin-21 ./mvnw -B verify
```

## Design notes

- **All errors at once.** Rules don't stop at the first failure, so one upload shows everything that needs fixing.
- **Money is `BigDecimal`.** VAT is rounded half-up to 2 decimals, and declared amounts may differ from calculated ones by at most 0.01.
- **Safe XML parsing.** DOCTYPE declarations, external entities and XInclude are disabled (no XXE), amounts are limited to 18 integer and 6 fraction digits, and uploads are limited to 1 MB.
- **Duplicates under concurrency.** Duplicates are stored as `INVALID` (so there is a record of the attempt), which means the database cannot use a unique constraint. Instead, the service takes a PostgreSQL advisory lock on the invoice number for the transaction, so two simultaneous uploads of the same number cannot both pass the check. An integration test proves it.
- **"Today" is Turkish time.** The future-date rule uses an injected `Clock` in `Europe/Istanbul`, which also keeps the tests deterministic.

## Tech stack

- Java 21, Spring Boot 3.5, Maven (wrapper included)
- Spring Web, Spring Data JPA (Hibernate), Bean Validation
- PostgreSQL 16, Flyway
- springdoc-openapi (Swagger UI)
- JUnit 5, Mockito, AssertJ, Testcontainers, JaCoCo
- Docker, Docker Compose
- GitHub Actions
