# Stephen King Books

Application Spring Boot + Thymeleaf qui affiche la liste des livres de Stephen King
(API publique [Stephen King API](https://stephen-king-api.onrender.com/docs), gratuite, sans clé),
permet de suivre ceux qu'on a lus, et de les cocher en scannant leur code-barres avec la caméra du téléphone.

## Fonctionnalités

- `/books` : liste des livres, recherche par titre, tri (année / titre / pages), filtre lus / non lus,
  barre de progression, case à cocher « lu » sur chaque ligne
- `/books/{id}` : fiche détaillée (éditeur, ISBN, distinctions, personnages, lieux, couverture),
  bouton « Marquer comme lu / non lu » et date de lecture
- `/scan` : scan du **code-barres ISBN** au dos du livre
  - caméra en direct (nécessite https, voir plus bas)
  - ou photo du code-barres (fonctionne aussi en http)
  - ou saisie manuelle de l'ISBN
- Les lectures sont enregistrées dans une base H2 locale : `data/reading.mv.db`

### Comment un ISBN est reconnu

1. ISBN identique à celui de l'API Stephen King (édition originale) ;
2. sinon [Open Library](https://openlibrary.org/developers/api) donne l'édition, puis l'œuvre, dont le titre
   est en général le titre original : « Ça, tome 1 » (Le Livre de Poche) → « It ». On vérifie aussi que
   l'auteur est bien Stephen King ;
3. si plusieurs livres correspondent (ex. *The Stand* / *The Stand Uncut*), l'application les propose.

Les recueils de nouvelles et essais (*Night Shift*, *On Writing*...) ne sont pas dans la liste de l'API
et ne peuvent donc pas être cochés.

## Lancer

Prérequis : Java 21 (Maven n'est pas nécessaire, le wrapper est fourni).

### Sur l'ordinateur (http)

```bash
mvnw.cmd spring-boot:run          # macOS/Linux : ./mvnw spring-boot:run
```

Puis http://localhost:8080.

### Depuis le téléphone, avec la caméra en direct : tunnel Cloudflare (recommandé)

Les navigateurs n'autorisent la caméra que sur une page https de confiance. Le plus simple est un tunnel
Cloudflare gratuit, qui fournit un vrai certificat reconnu par tous les téléphones (rien à installer dessus) :

```powershell
mvnw.cmd spring-boot:run                                    # terminal 1 : l'application en http
powershell -ExecutionPolicy Bypass -File tools\tunnel.ps1   # terminal 2 : le tunnel
```

Le tunnel affiche une adresse `https://xxx.trycloudflare.com` (différente à chaque lancement) :
ouvrez-la sur le téléphone en ajoutant `/scan`.

> Tant que le tunnel tourne, l'application est joignable depuis Internet par cette adresse aléatoire,
> sans mot de passe. Arrêtez-le (Ctrl+C) quand vous avez fini de scanner.

### Variante : https local avec une autorité de certification

Ne fonctionne que si le téléphone accepte l'autorité locale installée à la main (ça n'a pas été le cas
sur tous les appareils testés). Les navigateurs n'autorisent la caméra que sur une page https **de confiance** (ou localhost) : avec un simple
certificat auto-signé, Chrome refuse la caméra sans rien demander. Le script crée donc une petite autorité de
certification (CA) locale, à installer une fois sur le téléphone :

```powershell
powershell -ExecutionPolicy Bypass -File tools\generate-cert.ps1   # crée certs/ca.crt et certs/dev-keystore.p12
mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=https"
```

Sur le téléphone (Android + Chrome), connecté au **même Wi-Fi** :

1. Ouvrir `https://<ip-du-pc>:8443/ca.crt` (accepter l'avertissement cette seule fois) : le fichier est téléchargé.
2. Paramètres → Sécurité (et confidentialité) → Plus de paramètres → Chiffrement et identifiants →
   Installer un certificat → **Certificat CA** → choisir le fichier téléchargé.
   (Le chemin varie selon la marque : chercher « certificat CA » dans la recherche des paramètres.)
3. Fermer complètement Chrome, puis ouvrir `https://<ip-du-pc>:8443/scan` : plus d'avertissement,
   et Chrome demande l'accès à la caméra.

- Si la page ne s'ouvre pas, autorisez Java dans le pare-feu Windows (réseau privé) pour le port 8443.
- Si l'adresse IP de l'ordinateur change, relancez `generate-cert.ps1` : la CA est conservée,
  il n'y a rien à réinstaller sur le téléphone.
- Pour retirer la CA plus tard : Chiffrement et identifiants → Identifiants de l'utilisateur.

> L'API Stephen King est hébergée sur une offre gratuite qui se met en veille : le premier chargement
> peut prendre 30 à 50 secondes. La liste est ensuite gardée en mémoire pendant 1 h.

## Tests

```bash
mvnw.cmd test
```

## Structure

| Package   | Rôle                                                                     |
|-----------|--------------------------------------------------------------------------|
| `client`  | `StephenKingApiClient` (liste des livres, en cache), `OpenLibraryClient` |
| `model`   | Records `Book`, `CharacterRef`, `PlaceRef`, `ApiResponse`                |
| `reading` | Entité `ReadBook`, son repository JPA et `ReadingService`                |
| `scan`    | `Isbn` (validation, ISBN-10 → 13), `IsbnLookupService`, `ScanResult`     |
| `service` | `BookService` : recherche, filtre et tri                                 |
| `web`     | `BookController` (pages), `ScanController` (page de scan + API JSON)     |

Côté navigateur : `static/js/scan.js` utilise [ZXing](https://github.com/zxing-js/browser)
(`static/js/vendor/zxing-browser.min.js`, inclus localement) pour lire les code-barres.

### API JSON

| Méthode | URL                     | Corps                | Réponse                                    |
|---------|-------------------------|----------------------|--------------------------------------------|
| POST    | `/api/scan`             | `{"isbn": "978..."}` | statut, titre détecté, livres candidats    |
| POST    | `/api/books/{id}/read`  | —                    | `{"id": 19, "title": "It", "read": true}` |
