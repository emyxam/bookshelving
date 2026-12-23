package com.example.stephenking.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Un livre tel que renvoyé par https://stephen-king-api.onrender.com/api/books.
 * L'API utilise des noms de champs avec majuscule (Title, Year...), d'où les @JsonProperty.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Book(
        int id,
        @JsonProperty("Year") Integer year,
        @JsonProperty("Title") String title,
        String handle,
        @JsonProperty("Publisher") String publisher,
        @JsonProperty("ISBN") String isbn,
        @JsonProperty("Pages") Integer pages,
        @JsonProperty("Notes") List<String> notes,
        List<CharacterRef> villains,
        List<CharacterRef> protagonists,
        List<PlaceRef> places
) {
    public Book {
        notes = notes == null ? List.of() : notes;
        villains = villains == null ? List.of() : villains;
        protagonists = protagonists == null ? List.of() : protagonists;
        places = places == null ? List.of() : places;
    }

    /** Lien vers la fiche Open Library à partir de l'ISBN (pratique pour la couverture). */
    public String coverUrl() {
        if (isbn == null || isbn.isBlank()) {
            return null;
        }
        return "https://covers.openlibrary.org/b/isbn/" + isbn.replace("-", "") + "-M.jpg?default=false";
    }
}
