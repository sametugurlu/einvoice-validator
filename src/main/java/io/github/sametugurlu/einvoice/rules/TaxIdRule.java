package io.github.sametugurlu.einvoice.rules;

import io.github.sametugurlu.einvoice.model.ErrorCode;
import io.github.sametugurlu.einvoice.model.ParsedInvoice;
import io.github.sametugurlu.einvoice.model.ValidationError;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Rule 2: seller and buyer tax IDs are a valid VKN (10 digits) or TCKN (11 digits),
 * including the check digits.
 */
@Component
@Order(20)
public class TaxIdRule implements ValidationRule {

    @Override
    public List<ValidationError> validate(ParsedInvoice invoice) {
        List<ValidationError> errors = new ArrayList<>();
        check(errors, invoice.sellerTaxId(), "sellerTaxId");
        check(errors, invoice.buyerTaxId(), "buyerTaxId");
        return errors;
    }

    private static void check(List<ValidationError> errors, String taxId, String field) {
        if (taxId == null) {
            return;
        }
        if (!taxId.matches("\\d{10}|\\d{11}")) {
            errors.add(new ValidationError(ErrorCode.INVALID_TAX_ID_FORMAT, field,
                    "Tax ID must be a 10-digit VKN or an 11-digit TCKN"));
        } else if (taxId.length() == 10 && !TaxIdChecksum.isValidVkn(taxId)) {
            errors.add(new ValidationError(ErrorCode.INVALID_VKN, field,
                    "VKN " + taxId + " fails the checksum"));
        } else if (taxId.length() == 11 && !TaxIdChecksum.isValidTckn(taxId)) {
            errors.add(new ValidationError(ErrorCode.INVALID_TCKN, field,
                    "TCKN " + taxId + " fails the checksum"));
        }
    }
}
