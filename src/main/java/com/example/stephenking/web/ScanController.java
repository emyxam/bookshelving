package com.example.stephenking.web;

import com.example.stephenking.reading.ReadBook;
import com.example.stephenking.reading.ReadingService;
import com.example.stephenking.scan.IsbnLookupService;
import com.example.stephenking.scan.ScanResult;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.client.RestClientException;

import java.util.Map;

/** Page de scan (caméra) et API JSON utilisée par son JavaScript. */
@Controller
public class ScanController {

    private final IsbnLookupService lookupService;
    private final ReadingService readingService;

    public ScanController(IsbnLookupService lookupService, ReadingService readingService) {
        this.lookupService = lookupService;
        this.readingService = readingService;
    }

    @GetMapping("/scan")
    public String scanPage() {
        return "scan";
    }

    public record ScanRequest(String isbn) {
    }

    @PostMapping("/api/scan")
    @ResponseBody
    public ScanResult scan(@RequestBody ScanRequest request) {
        return lookupService.lookup(request.isbn());
    }

    @PostMapping("/api/books/{id}/read")
    @ResponseBody
    public Map<String, Object> markAsRead(@PathVariable int id) {
        ReadBook entry = readingService.markAsRead(id);
        return Map.of("id", entry.getBookId(), "title", entry.getTitle(), "read", true);
    }

    @ExceptionHandler(RestClientException.class)
    public ResponseEntity<Map<String, String>> remoteError(RestClientException e) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("message", "Service distant indisponible, réessayez dans quelques secondes."));
    }
}
