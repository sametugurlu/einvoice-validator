package io.github.sametugurlu.einvoice.rules;

import io.github.sametugurlu.einvoice.model.ErrorCode;
import io.github.sametugurlu.einvoice.model.ParsedInvoice;
import io.github.sametugurlu.einvoice.model.ValidationError;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/** Rule 7: the issue date is not after today (in the clock's time zone, Europe/Istanbul). */
@Component
@Order(70)
public class IssueDateRule implements ValidationRule {

    private final Clock clock;

    public IssueDateRule(Clock clock) {
        this.clock = clock;
    }

    @Override
    public List<ValidationError> validate(ParsedInvoice invoice) {
        LocalDate today = LocalDate.now(clock);
        if (invoice.issueDate() != null && invoice.issueDate().isAfter(today)) {
            return List.of(new ValidationError(ErrorCode.ISSUE_DATE_IN_FUTURE, "issueDate",
                    "Issue date " + invoice.issueDate() + " is in the future (today is " + today + ")"));
        }
        return List.of();
    }
}
