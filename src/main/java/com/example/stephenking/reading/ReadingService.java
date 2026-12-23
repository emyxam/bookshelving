package com.example.stephenking.reading;

import com.example.stephenking.client.StephenKingApiClient;
import com.example.stephenking.model.Book;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Suivi des livres lus. */
@Service
public class ReadingService {

    private final ReadBookRepository repository;
    private final StephenKingApiClient apiClient;

    public ReadingService(ReadBookRepository repository, StephenKingApiClient apiClient) {
        this.repository = repository;
        this.apiClient = apiClient;
    }

    @Transactional(readOnly = true)
    public Set<Integer> readBookIds() {
        return repository.findAll().stream().map(ReadBook::getBookId).collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public Optional<ReadBook> find(int bookId) {
        return repository.findById(bookId);
    }

    /** Marque le livre comme lu (sans effet s'il l'est déjà : la date d'origine est conservée). */
    @Transactional
    public ReadBook markAsRead(int bookId) {
        return repository.findById(bookId).orElseGet(() -> {
            Book book = apiClient.findBook(bookId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Livre introuvable"));
            return repository.save(new ReadBook(bookId, book.title(), LocalDateTime.now()));
        });
    }

    @Transactional
    public void markAsUnread(int bookId) {
        repository.deleteById(bookId);
    }
}
