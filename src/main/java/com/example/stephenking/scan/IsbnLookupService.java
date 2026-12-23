package com.example.stephenking.scan;

import com.example.stephenking.client.OpenLibraryClient;
import com.example.stephenking.client.OpenLibraryClient.Edition;
import com.example.stephenking.client.OpenLibraryClient.Work;
import com.example.stephenking.client.StephenKingApiClient;
import com.example.stephenking.model.Book;
import com.example.stephenking.reading.ReadingService;
import com.example.stephenking.scan.ScanResult.Candidate;
import com.example.stephenking.scan.ScanResult.Status;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Retrouve un livre de Stephen King à partir d'un ISBN scanné.
 * <ol>
 *   <li>ISBN identique à celui de l'API Stephen King (édition originale) ;</li>
 *   <li>sinon, Open Library donne l'édition puis l'œuvre, dont le titre (souvent le titre original
 *       anglais, ex. « Ça » → « It ») est comparé aux titres de l'API.</li>
 * </ol>
 */
@Service
public class IsbnLookupService {

    /** Identifiant de Stephen King sur Open Library. */
    static final String STEPHEN_KING_OL_KEY = "/authors/OL19981A";

    private final StephenKingApiClient stephenKingApi;
    private final OpenLibraryClient openLibrary;
    private final ReadingService readingService;

    public IsbnLookupService(StephenKingApiClient stephenKingApi, OpenLibraryClient openLibrary,
                             ReadingService readingService) {
        this.stephenKingApi = stephenKingApi;
        this.openLibrary = openLibrary;
        this.readingService = readingService;
    }

    public ScanResult lookup(String rawIsbn) {
        Optional<String> isbnOpt = Isbn.toIsbn13(rawIsbn);
        if (isbnOpt.isEmpty()) {
            return new ScanResult(rawIsbn, Status.INVALID_ISBN, null, List.of(),
                    "Ce code n'est pas un ISBN valide. Visez le code-barres qui commence par 978 ou 979.");
        }
        String isbn = isbnOpt.get();
        List<Book> books = stephenKingApi.fetchBooks();
        Set<Integer> readIds = readingService.readBookIds();

        // 1. Correspondance directe avec l'ISBN de l'API
        List<Book> direct = books.stream()
                .filter(b -> Isbn.toIsbn13(b.isbn()).map(isbn::equals).orElse(false))
                .toList();
        if (!direct.isEmpty()) {
            return result(isbn, direct.getFirst().title(), direct, readIds, false);
        }

        // 2. Open Library : édition → œuvre(s)
        Optional<Edition> edition = openLibrary.findEditionByIsbn(isbn);
        if (edition.isEmpty()) {
            return new ScanResult(isbn, Status.NOT_FOUND, null, List.of(),
                    "ISBN " + isbn + " inconnu d'Open Library. Choisissez le livre dans la liste.");
        }

        Set<String> titles = new LinkedHashSet<>();
        Set<String> authorKeys = new LinkedHashSet<>();
        edition.get().authors().forEach(a -> authorKeys.add(a.key()));
        for (OpenLibraryClient.Key workKey : edition.get().works()) {
            openLibrary.findWork(workKey.key()).ifPresent(work -> {
                titles.add(work.title());
                work.authors().stream()
                        .filter(wa -> wa.author() != null)
                        .forEach(wa -> authorKeys.add(wa.author().key()));
            });
        }
        titles.add(edition.get().title());
        titles.remove(null);

        String detectedTitle = edition.get().works().isEmpty() ? edition.get().title() : titles.iterator().next();
        boolean byKing = authorKeys.contains(STEPHEN_KING_OL_KEY);
        if (!authorKeys.isEmpty() && !byKing) {
            return new ScanResult(isbn, Status.NOT_KING, edition.get().title(), List.of(),
                    "« " + edition.get().title() + " » n'est pas un livre de Stephen King.");
        }

        return result(isbn, detectedTitle, matchByTitle(books, titles), readIds, true);
    }

    private static ScanResult result(String isbn, String detectedTitle, List<Book> matches,
                                     Set<Integer> readIds, boolean viaOpenLibrary) {
        List<Candidate> candidates = matches.stream()
                .map(b -> new Candidate(b.id(), b.title(), b.year(), readIds.contains(b.id())))
                .toList();
        if (candidates.size() == 1) {
            return new ScanResult(isbn, Status.MATCH, detectedTitle, candidates, null);
        }
        if (candidates.size() > 1) {
            return new ScanResult(isbn, Status.AMBIGUOUS, detectedTitle, candidates,
                    "Plusieurs livres correspondent : choisissez le bon.");
        }
        return new ScanResult(isbn, Status.NOT_IN_CATALOG, detectedTitle, List.of(),
                (viaOpenLibrary ? "« " + detectedTitle + " » " : "Ce livre ")
                        + "n'a pas été trouvé dans la liste des romans de l'API. Choisissez-le manuellement.");
    }

    /**
     * Titres identiques après normalisation (titre complet ou sous-titre après « : », pour les séries comme
     * « The Dark Tower I: The Gunslinger »), sinon titres qui commencent l'un par l'autre.
     */
    static List<Book> matchByTitle(List<Book> books, Set<String> titles) {
        List<String> wanted = titles.stream().map(IsbnLookupService::normalizeTitle).filter(t -> !t.isEmpty()).toList();

        List<Book> exact = books.stream()
                .filter(b -> wanted.contains(normalizeTitle(b.title())))
                .toList();
        if (exact.isEmpty()) {
            exact = books.stream()
                    .filter(b -> b.title() != null && b.title().contains(":"))
                    .filter(b -> wanted.contains(normalizeTitle(b.title().substring(b.title().lastIndexOf(':') + 1))))
                    .toList();
        }
        if (!exact.isEmpty()) {
            return exact;
        }
        List<Book> partial = new ArrayList<>();
        for (Book b : books) {
            String t = normalizeTitle(b.title());
            if (t.isEmpty()) {
                continue;
            }
            for (String w : wanted) {
                if (t.startsWith(w + " ") || w.startsWith(t + " ")) {
                    partial.add(b);
                    break;
                }
            }
        }
        return partial;
    }

    /**
     * « It [1/2] » → « it », « 'Salem's Lot » → « salems lot », « The Shining » → « shining »,
     * « Ça, tome 1 » → « ca ».
     */
    static String normalizeTitle(String title) {
        if (title == null) {
            return "";
        }
        String s = title.replaceAll("\\[.*?]|\\(.*?\\)", " ");
        s = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        s = s.toLowerCase(Locale.ROOT).replaceAll("['’`]", "");
        s = s.replaceAll("\\b(tome|volume|vol|part|partie|book|livre)\\s*\\d+\\b", " ");
        s = s.replaceAll("[^a-z0-9]+", " ").trim();
        s = s.replaceFirst("^(the|a|an|le|la|les|l) ", "");
        return s;
    }
}
