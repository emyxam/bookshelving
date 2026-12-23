package com.example.stephenking.scan;

import java.util.Optional;

/** Utilitaires ISBN : nettoyage et conversion ISBN-10 → ISBN-13. */
public final class Isbn {

    private Isbn() {
    }

    /**
     * Normalise un ISBN (tirets, espaces) en ISBN-13.
     *
     * @return l'ISBN-13, ou vide si la valeur n'est pas un ISBN valide
     */
    public static Optional<String> toIsbn13(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String s = raw.replaceAll("[^0-9Xx]", "").toUpperCase();
        if (s.length() == 10 && isValidIsbn10(s)) {
            String base = "978" + s.substring(0, 9);
            return Optional.of(base + isbn13CheckDigit(base));
        }
        if (s.length() == 13 && s.matches("97[89]\\d{10}")
                && isbn13CheckDigit(s.substring(0, 12)) == s.charAt(12) - '0') {
            return Optional.of(s);
        }
        return Optional.empty();
    }

    private static boolean isValidIsbn10(String s) {
        if (!s.matches("\\d{9}[\\dX]")) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 10; i++) {
            int v = s.charAt(i) == 'X' ? 10 : s.charAt(i) - '0';
            sum += v * (10 - i);
        }
        return sum % 11 == 0;
    }

    private static int isbn13CheckDigit(String first12) {
        int sum = 0;
        for (int i = 0; i < 12; i++) {
            sum += (first12.charAt(i) - '0') * (i % 2 == 0 ? 1 : 3);
        }
        return (10 - sum % 10) % 10;
    }
}
