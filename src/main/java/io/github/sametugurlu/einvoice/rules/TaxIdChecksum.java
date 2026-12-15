package io.github.sametugurlu.einvoice.rules;

/**
 * Checksum algorithms for Turkish tax identifiers.
 *
 * <ul>
 *   <li>VKN (Vergi Kimlik Numarasi): 10 digits, used by companies.</li>
 *   <li>TCKN (T.C. Kimlik Numarasi): 11 digits, used by individuals.</li>
 * </ul>
 */
public final class TaxIdChecksum {

    private TaxIdChecksum() {
    }

    public static boolean isValidVkn(String vkn) {
        if (vkn == null || !vkn.matches("\\d{10}")) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 9; i++) {
            int digit = vkn.charAt(i) - '0';
            int shifted = (digit + 9 - i) % 10;
            if (shifted != 0) {
                int weighted = (shifted * (1 << (9 - i))) % 9;
                sum += weighted == 0 ? 9 : weighted;
            }
        }
        int checkDigit = (10 - sum % 10) % 10;
        return checkDigit == vkn.charAt(9) - '0';
    }

    public static boolean isValidTckn(String tckn) {
        if (tckn == null || !tckn.matches("\\d{11}") || tckn.charAt(0) == '0') {
            return false;
        }
        int[] d = tckn.chars().map(c -> c - '0').toArray();
        int oddSum = d[0] + d[2] + d[4] + d[6] + d[8];
        int evenSum = d[1] + d[3] + d[5] + d[7];
        int tenth = Math.floorMod(oddSum * 7 - evenSum, 10);
        int eleventh = (oddSum + evenSum + d[9]) % 10;
        return d[9] == tenth && d[10] == eleventh;
    }
}
