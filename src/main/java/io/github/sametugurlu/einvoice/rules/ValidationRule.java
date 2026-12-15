package io.github.sametugurlu.einvoice.rules;

import io.github.sametugurlu.einvoice.model.ParsedInvoice;
import io.github.sametugurlu.einvoice.model.ValidationError;

import java.util.List;

/**
 * A single business or tax rule. Implementations are Spring components and are picked
 * up automatically; add {@code @Order} to control where their errors appear in a report.
 *
 * <p>A rule only checks what it is about. When the values it needs are missing it returns
 * no errors, because {@link RequiredFieldsRule} already reports missing data.
 */
public interface ValidationRule {

    List<ValidationError> validate(ParsedInvoice invoice);
}
