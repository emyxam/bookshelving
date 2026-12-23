package com.example.stephenking.reading;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Un livre marqué comme lu. L'identifiant est celui du livre dans l'API Stephen King. */
@Entity
@Table(name = "read_book")
public class ReadBook {

    @Id
    private Integer bookId;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private LocalDateTime readAt;

    protected ReadBook() {
        // pour JPA
    }

    public ReadBook(Integer bookId, String title, LocalDateTime readAt) {
        this.bookId = bookId;
        this.title = title;
        this.readAt = readAt;
    }

    public Integer getBookId() {
        return bookId;
    }

    public String getTitle() {
        return title;
    }

    public LocalDateTime getReadAt() {
        return readAt;
    }
}
