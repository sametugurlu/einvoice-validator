package io.github.sametugurlu.einvoice.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class TaxIdChecksumTest {

    @ParameterizedTest
    @ValueSource(strings = {"1234567890", "9876543217", "1111111114", "5555555553", "0000000001"})
    void acceptsValidVkn(String vkn) {
        assertThat(TaxIdChecksum.isValidVkn(vkn)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"1234567891", "9876543210", "0000000000", "123456789", "12345678901", "12345678a0"})
    void rejectsInvalidVkn(String vkn) {
        assertThat(TaxIdChecksum.isValidVkn(vkn)).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    void rejectsNullOrEmptyVkn(String vkn) {
        assertThat(TaxIdChecksum.isValidVkn(vkn)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345678950", "98765432150", "10000000146"})
    void acceptsValidTckn(String tckn) {
        assertThat(TaxIdChecksum.isValidTckn(tckn)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "12345678951", // wrong 11th digit
            "12345678940", // wrong 10th digit
            "00000000000", // starts with zero
            "02345678950", // starts with zero
            "1234567895",  // too short
            "1234567895a"  // not numeric
    })
    void rejectsInvalidTckn(String tckn) {
        assertThat(TaxIdChecksum.isValidTckn(tckn)).isFalse();
    }

    @Test
    void rejectsNullTckn() {
        assertThat(TaxIdChecksum.isValidTckn(null)).isFalse();
    }
}
