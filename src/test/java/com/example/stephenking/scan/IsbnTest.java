package com.example.stephenking.scan;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IsbnTest {

    @Test
    void isbn13AvecTirets() {
        assertThat(Isbn.toIsbn13("978-0-385-08695-0")).contains("9780385086950");
    }

    @Test
    void isbn10ConvertiEnIsbn13() {
        // « Ça, tome 1 », Le Livre de Poche
        assertThat(Isbn.toIsbn13("2-253-15134-3")).contains("9782253151340");
    }

    @Test
    void isbn10AvecCleX() {
        assertThat(Isbn.toIsbn13("080442957X")).contains("9780804429573");
    }

    @Test
    void cleDeControleInvalide() {
        assertThat(Isbn.toIsbn13("9782253151341")).isEmpty();
        assertThat(Isbn.toIsbn13("2253151344")).isEmpty();
    }

    @Test
    void codeQuiNestPasUnIsbn() {
        assertThat(Isbn.toIsbn13("3017620422003")).isEmpty(); // EAN alimentaire
        assertThat(Isbn.toIsbn13(null)).isEmpty();
        assertThat(Isbn.toIsbn13("abc")).isEmpty();
    }
}
