package com.example.stephenking.scan;

import com.example.stephenking.client.OpenLibraryClient;
import com.example.stephenking.client.OpenLibraryClient.Edition;
import com.example.stephenking.client.OpenLibraryClient.Key;
import com.example.stephenking.client.OpenLibraryClient.Work;
import com.example.stephenking.client.OpenLibraryClient.WorkAuthor;
import com.example.stephenking.client.StephenKingApiClient;
import com.example.stephenking.model.Book;
import com.example.stephenking.reading.ReadingService;
import com.example.stephenking.scan.ScanResult.Status;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IsbnLookupServiceTest {

    private static final List<Key> KING = List.of(new Key(IsbnLookupService.STEPHEN_KING_OL_KEY));

    private final StephenKingApiClient skApi = mock(StephenKingApiClient.class);
    private final OpenLibraryClient openLibrary = mock(OpenLibraryClient.class);
    private final ReadingService reading = mock(ReadingService.class);
    private IsbnLookupService service;

    @BeforeEach
    void setUp() {
        when(skApi.fetchBooks()).thenReturn(List.of(
                book(1, "Carrie", "978-0-385-08695-0"),
                book(2, "'Salem's Lot", null),
                book(3, "The Shining", null),
                book(4, "It", null),
                book(5, "The Stand", null),
                book(6, "The Stand Uncut", null)
        ));
        when(reading.readBookIds()).thenReturn(Set.of(3));
        service = new IsbnLookupService(skApi, openLibrary, reading);
    }

    @Test
    void isbnDeLApiReconnuSansOpenLibrary() {
        ScanResult r = service.lookup("9780385086950");
        assertThat(r.status()).isEqualTo(Status.MATCH);
        assertThat(r.candidates()).singleElement().satisfies(c -> assertThat(c.title()).isEqualTo("Carrie"));
        verify(openLibrary, never()).findEditionByIsbn(anyString());
    }

    @Test
    void editionFrancaiseRetrouveeParLeTitreOriginal() {
        when(openLibrary.findEditionByIsbn("9782253151340"))
                .thenReturn(Optional.of(new Edition("Ca, tome 1", List.of(new Key("/works/OL14916816W")), List.of())));
        when(openLibrary.findWork("/works/OL14916816W"))
                .thenReturn(Optional.of(new Work("It [1/2]", List.of(new WorkAuthor(KING.getFirst())))));

        ScanResult r = service.lookup("2253151343");

        assertThat(r.status()).isEqualTo(Status.MATCH);
        assertThat(r.detectedTitle()).isEqualTo("It [1/2]");
        assertThat(r.candidates()).singleElement().satisfies(c -> {
            assertThat(c.id()).isEqualTo(4);
            assertThat(c.read()).isFalse();
        });
    }

    @Test
    void livreDejaLuSignale() {
        when(openLibrary.findEditionByIsbn(anyString()))
                .thenReturn(Optional.of(new Edition("Shining", List.of(), KING)));
        ScanResult r = service.lookup("9782253151340");
        assertThat(r.candidates()).singleElement().satisfies(c -> assertThat(c.read()).isTrue());
    }

    @Test
    void livreDUnAutreAuteurRefuse() {
        when(openLibrary.findEditionByIsbn(anyString()))
                .thenReturn(Optional.of(new Edition("Femmes qui courent avec les loups", List.of(),
                        List.of(new Key("/authors/OL452231A")))));
        assertThat(service.lookup("9782253151340").status()).isEqualTo(Status.NOT_KING);
    }

    @Test
    void isbnInconnu() {
        when(openLibrary.findEditionByIsbn(anyString())).thenReturn(Optional.empty());
        assertThat(service.lookup("9782253151340").status()).isEqualTo(Status.NOT_FOUND);
    }

    @Test
    void isbnInvalide() {
        assertThat(service.lookup("123").status()).isEqualTo(Status.INVALID_ISBN);
    }

    @Test
    void normalisationDesTitres() {
        assertThat(IsbnLookupService.normalizeTitle("It [1/2]")).isEqualTo("it");
        assertThat(IsbnLookupService.normalizeTitle("'Salem's Lot")).isEqualTo("salems lot");
        assertThat(IsbnLookupService.normalizeTitle("The Shining")).isEqualTo("shining");
        assertThat(IsbnLookupService.normalizeTitle("Ça, tome 1")).isEqualTo("ca");
    }

    @Test
    void correspondanceExactePrioritaireSurPartielle() {
        List<Book> books = skApi.fetchBooks();
        assertThat(IsbnLookupService.matchByTitle(books, Set.of("The Stand"))).extracting(Book::id).containsExactly(5);
        // Pas d'égalité exacte : on propose les titres qui commencent pareil, l'utilisateur choisit
        assertThat(IsbnLookupService.matchByTitle(books, Set.of("The Stand: Uncut and Complete")))
                .extracting(Book::id).containsExactlyInAnyOrder(5, 6);
        assertThat(IsbnLookupService.matchByTitle(books, Set.of("Misery"))).isEmpty();
    }

    @Test
    void tomeDeSerieReconnuParSonSousTitre() {
        List<Book> books = List.of(
                book(10, "The Dark Tower I: The Gunslinger", null),
                book(11, "The Dark Tower II: The Drawing of the Three", null));
        assertThat(IsbnLookupService.matchByTitle(books, Set.of("The Drawing of the Three")))
                .extracting(Book::id).containsExactly(11);
    }

    private static Book book(int id, String title, String isbn) {
        return new Book(id, 1980, title, null, null, isbn, 300, null, null, null, null);
    }
}
