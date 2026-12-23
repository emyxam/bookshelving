package com.example.stephenking.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Client Open Library (https://openlibrary.org/developers/api), utilisé pour retrouver
 * le titre original et l'auteur d'un livre à partir de l'ISBN de n'importe quelle édition
 * (française, poche...).
 */
@Component
public class OpenLibraryClient {

    private final RestClient restClient;

    public OpenLibraryClient(@Value("${open-library.base-url}") String baseUrl,
                             @Value("${open-library.timeout:15s}") Duration timeout) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(timeout);
        requestFactory.setReadTimeout(timeout);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.USER_AGENT, "stephen-king-books/1.0")
                .build();
    }

    /** GET /isbn/{isbn}.json (Open Library redirige vers la fiche de l'édition). */
    public Optional<Edition> findEditionByIsbn(String isbn) {
        try {
            return Optional.ofNullable(restClient.get().uri("/isbn/{isbn}.json", isbn).retrieve().body(Edition.class));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }

    /** GET /works/OL...W.json : l'œuvre, dont le titre est en général le titre original. */
    public Optional<Work> findWork(String workKey) {
        try {
            return Optional.ofNullable(restClient.get().uri(workKey + ".json").retrieve().body(Work.class));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Edition(String title, List<Key> works, List<Key> authors) {
        public Edition {
            works = works == null ? List.of() : works;
            authors = authors == null ? List.of() : authors;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Work(String title, List<WorkAuthor> authors) {
        public Work {
            authors = authors == null ? List.of() : authors;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record WorkAuthor(Key author) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Key(String key) {
    }
}
