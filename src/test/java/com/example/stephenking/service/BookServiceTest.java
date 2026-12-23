package com.example.stephenking.service;

import com.example.stephenking.client.StephenKingApiClient;
import com.example.stephenking.model.Book;
import com.example.stephenking.service.BookService.ReadFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BookServiceTest {

    private BookService service;

    @BeforeEach
    void setUp() {
        StephenKingApiClient client = mock(StephenKingApiClient.class);
        when(client.fetchBooks()).thenReturn(List.of(
                book(2, "Salem's Lot", 1975, 439),
                book(1, "Carrie", 1974, 199),
                book(3, "The Shining", 1977, 447)
        ));
        service = new BookService(client);
    }

    @Test
    void triParAnneeParDefaut() {
        assertThat(service.findBooks(null, null, ReadFilter.ALL, Set.of())).extracting(Book::title)
                .containsExactly("Carrie", "Salem's Lot", "The Shining");
    }

    @Test
    void triParTitre() {
        assertThat(service.findBooks(null, "title", ReadFilter.ALL, Set.of())).extracting(Book::title)
                .containsExactly("Carrie", "Salem's Lot", "The Shining");
    }

    @Test
    void triParPagesDecroissant() {
        assertThat(service.findBooks(null, "pages", ReadFilter.ALL, Set.of())).extracting(Book::title)
                .containsExactly("The Shining", "Salem's Lot", "Carrie");
    }

    @Test
    void filtreParTitreInsensibleALaCasse() {
        assertThat(service.findBooks("  shin ", "year", ReadFilter.ALL, Set.of())).extracting(Book::title)
                .containsExactly("The Shining");
    }

    @Test
    void filtreLusEtNonLus() {
        Set<Integer> lus = Set.of(1, 3);
        assertThat(service.findBooks(null, "year", ReadFilter.READ, lus)).extracting(Book::title)
                .containsExactly("Carrie", "The Shining");
        assertThat(service.findBooks(null, "year", ReadFilter.UNREAD, lus)).extracting(Book::title)
                .containsExactly("Salem's Lot");
    }

    @Test
    void filtreInconnuEquivautATous() {
        assertThat(ReadFilter.parse("n'importe quoi")).isEqualTo(ReadFilter.ALL);
        assertThat(ReadFilter.parse("read")).isEqualTo(ReadFilter.READ);
    }

    private static Book book(int id, String title, int year, int pages) {
        return new Book(id, year, title, null, "Doubleday", null, pages, null, null, null, null);
    }
}
