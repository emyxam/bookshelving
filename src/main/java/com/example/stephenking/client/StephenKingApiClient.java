package com.example.stephenking.client;

import com.example.stephenking.model.ApiResponse;
import com.example.stephenking.model.Book;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Client HTTP vers l'API publique Stephen King (https://stephen-king-api.onrender.com).
 * Aucune clé d'API n'est nécessaire. La liste (qui contient déjà tous les détails de chaque livre)
 * est gardée en mémoire pour éviter d'attendre l'API à chaque page.
 */
@Component
public class StephenKingApiClient {

    private final RestClient restClient;
    private final Duration cacheTtl;

    private volatile List<Book> cachedBooks;
    private volatile Instant cachedAt = Instant.EPOCH;

    public StephenKingApiClient(@Value("${stephen-king.api.base-url}") String baseUrl,
                                @Value("${stephen-king.api.timeout:60s}") Duration timeout,
                                @Value("${stephen-king.api.cache-ttl:1h}") Duration cacheTtl) {
        // L'API est hébergée sur une offre gratuite qui "s'endort" : le premier appel peut être lent.
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(timeout);
        requestFactory.setReadTimeout(timeout);

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
        this.cacheTtl = cacheTtl;
    }

    public List<Book> fetchBooks() {
        List<Book> books = cachedBooks;
        if (books != null && Instant.now().isBefore(cachedAt.plus(cacheTtl))) {
            return books;
        }
        ApiResponse<List<Book>> response = restClient.get()
                .uri("/books")
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        books = response == null || response.data() == null ? List.of() : List.copyOf(response.data());
        cachedBooks = books;
        cachedAt = Instant.now();
        return books;
    }

    public Optional<Book> findBook(int id) {
        return fetchBooks().stream().filter(b -> b.id() == id).findFirst();
    }
}
