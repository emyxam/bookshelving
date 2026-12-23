package com.example.stephenking.service;

import com.example.stephenking.client.StephenKingApiClient;
import com.example.stephenking.model.Book;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
public class BookService {

    /** Filtre sur le statut de lecture. */
    public enum ReadFilter { ALL, READ, UNREAD;

        public static ReadFilter parse(String value) {
            if (value == null) {
                return ALL;
            }
            try {
                return valueOf(value.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return ALL;
            }
        }
    }

    private final StephenKingApiClient apiClient;

    public BookService(StephenKingApiClient apiClient) {
        this.apiClient = apiClient;
    }

    public List<Book> allBooks() {
        return apiClient.fetchBooks();
    }

    /**
     * Liste des livres, filtrée par titre (insensible à la casse) et par statut de lecture, puis triée.
     *
     * @param query   texte recherché dans le titre, ou null
     * @param sort    "year" (défaut), "title" ou "pages"
     * @param filter  tous / lus / non lus
     * @param readIds identifiants des livres lus
     */
    public List<Book> findBooks(String query, String sort, ReadFilter filter, Set<Integer> readIds) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);

        return apiClient.fetchBooks().stream()
                .filter(b -> q.isEmpty() || (b.title() != null && b.title().toLowerCase(Locale.ROOT).contains(q)))
                .filter(b -> switch (filter) {
                    case ALL -> true;
                    case READ -> readIds.contains(b.id());
                    case UNREAD -> !readIds.contains(b.id());
                })
                .sorted(comparatorFor(sort))
                .toList();
    }

    public Optional<Book> findBook(int id) {
        return apiClient.findBook(id);
    }

    private static Comparator<Book> comparatorFor(String sort) {
        return switch (sort == null ? "year" : sort) {
            case "title" -> Comparator.comparing(Book::title, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "pages" -> Comparator.comparing(Book::pages, Comparator.nullsLast(Comparator.reverseOrder()));
            default -> Comparator.comparing(Book::year, Comparator.nullsLast(Comparator.naturalOrder()));
        };
    }
}
