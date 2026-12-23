package com.example.stephenking.web;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Permet de télécharger depuis le téléphone le certificat de l'autorité locale (créé par
 * tools/generate-cert.ps1), pour l'installer et rendre la connexion https de confiance.
 * Ne contient que la partie publique du certificat.
 */
@RestController
public class CertificateController {

    @GetMapping("/ca.crt")
    public ResponseEntity<Resource> caCertificate() {
        FileSystemResource file = new FileSystemResource("certs/ca.crt");
        if (!file.exists()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/x-x509-ca-cert"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"stephen-king-books-ca.crt\"")
                .body(file);
    }
}
