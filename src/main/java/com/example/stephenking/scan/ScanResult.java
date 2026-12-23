package com.example.stephenking.scan;

import java.util.List;

/**
 * Résultat de la recherche d'un livre à partir d'un ISBN scanné.
 *
 * @param status        MATCH (un livre trouvé), AMBIGUOUS (plusieurs possibles), NOT_KING, NOT_IN_CATALOG,
 *                      NOT_FOUND ou INVALID_ISBN
 * @param detectedTitle titre trouvé sur Open Library, s'il y en a un
 */
public record ScanResult(String isbn, Status status, String detectedTitle, List<Candidate> candidates, String message) {

    public enum Status { MATCH, AMBIGUOUS, NOT_KING, NOT_IN_CATALOG, NOT_FOUND, INVALID_ISBN }

    public record Candidate(int id, String title, Integer year, boolean read) {
    }
}
