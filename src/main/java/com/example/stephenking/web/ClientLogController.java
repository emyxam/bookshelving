package com.example.stephenking.web;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reçoit les événements de diagnostic de la page de scan (ouverture de la caméra, erreurs...)
 * et les écrit dans les logs du serveur : permet de comprendre ce qui se passe sur le téléphone.
 */
@RestController
public class ClientLogController {

    private static final Logger log = LoggerFactory.getLogger("telephone");

    public record ClientEvent(String event, String detail) {
    }

    @PostMapping("/api/client-log")
    public ResponseEntity<Void> logEvent(@RequestBody ClientEvent e, HttpServletRequest request) {
        log.info("[scan] {} | {} | UA={}", truncate(e.event(), 80), truncate(e.detail(), 1000),
                truncate(request.getHeader(HttpHeaders.USER_AGENT), 200));
        return ResponseEntity.noContent().build();
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        String clean = s.replaceAll("[\\r\\n]", " ");
        return clean.length() <= max ? clean : clean.substring(0, max) + "…";
    }
}
