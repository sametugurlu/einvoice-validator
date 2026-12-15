package io.github.sametugurlu.einvoice.rules;

import io.github.sametugurlu.einvoice.model.ErrorCode;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static io.github.sametugurlu.einvoice.rules.InvoiceFixtures.validInvoice;
import static org.assertj.core.api.Assertions.assertThat;

class IssueDateRuleTest {

    private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");

    // 2026-12-15 10:00 in Istanbul
    private final IssueDateRule rule = new IssueDateRule(
            Clock.fixed(Instant.parse("2026-12-15T07:00:00Z"), ISTANBUL));

    @Test
    void pastDatePasses() {
        assertThat(rule.validate(validInvoice().issueDate(LocalDate.of(2026, 1, 1)).build())).isEmpty();
    }

    @Test
    void todayPasses() {
        assertThat(rule.validate(validInvoice().issueDate(LocalDate.of(2026, 12, 15)).build())).isEmpty();
    }

    @Test
    void tomorrowFails() {
        assertThat(rule.validate(validInvoice().issueDate(LocalDate.of(2026, 12, 16)).build()))
                .singleElement()
                .satisfies(e -> {
                    assertThat(e.code()).isEqualTo(ErrorCode.ISSUE_DATE_IN_FUTURE);
                    assertThat(e.field()).isEqualTo("issueDate");
                });
    }

    @Test
    void usesIstanbulDateNotUtc() {
        // 2026-12-15 22:30 UTC is already 2026-12-16 01:30 in Istanbul
        IssueDateRule lateEvening = new IssueDateRule(Clock.fixed(Instant.parse("2026-12-15T22:30:00Z"), ISTANBUL));

        assertThat(lateEvening.validate(validInvoice().issueDate(LocalDate.of(2026, 12, 16)).build())).isEmpty();
    }

    @Test
    void skipsMissingDate() {
        assertThat(rule.validate(validInvoice().issueDate(null).build())).isEmpty();
    }
}
