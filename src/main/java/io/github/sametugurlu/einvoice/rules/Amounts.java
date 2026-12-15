package io.github.sametugurlu.einvoice.rules;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Money arithmetic shared by the amount rules. */
final class Amounts {

    /** Largest difference still accepted between a declared and a calculated amount. */
    static final BigDecimal TOLERANCE = new BigDecimal("0.01");

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private Amounts() {
    }

    static boolean matches(BigDecimal expected, BigDecimal actual) {
        return expected.subtract(actual).abs().compareTo(TOLERANCE) <= 0;
    }

    /** Line total x VAT rate (a percentage), rounded half-up to 2 decimals. */
    static BigDecimal vatOf(BigDecimal lineTotal, BigDecimal vatRatePercent) {
        return lineTotal.multiply(vatRatePercent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    static String format(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
