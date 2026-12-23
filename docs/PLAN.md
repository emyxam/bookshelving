# Plan d'action — Bookshelving : suivi de mes lectures par scan ISBN

> Statut : plan validé à implémenter. Rédigé le 23/12/2026, décisions ajoutées le 24/12/2026
> (ajout sur confirmation, base vierge).
> La version « bibliothèque Stephen King » est conservée telle quelle dans la branche
> [`backup/stephen-king`](https://github.com/emyxam/bookshelving/tree/backup/stephen-king).

## 1. Objectif

Une application web (Spring Boot + Thymeleaf) qui sert à **suivre les livres que j'ai lus, en scannant
leur code-barres ISBN avec le téléphone** : romans, BD, mangas, essais… Aucun auteur en particulier.

### Comportement attendu au scan

| Situation | Ce que dit le téléphone | Ce qui se passe |
|---|---|---|
| ISBN **déjà dans mes lectures** | « Déjà lu » + titre + date de lecture (écran orange, double vibration) | **Rien** : aucune modification, la caméra reprend le scan |
| ISBN **inconnu de mes lectures**, trouvé dans les catalogues | « Nouveau livre » + couverture, titre, auteur, éditeur, tome (écran vert) | Bouton **« Ajouter à mes lectures »** (un appui) |
| ISBN introuvable dans tous les catalogues | « Livre non référencé » | Formulaire court pré-rempli avec l'ISBN (titre, auteur) pour l'ajouter à la main |
| Code qui n'est pas un ISBN (978/979) | « Ce n'est pas un ISBN » | Rien, la caméra reprend |

**Décidé (24/12/2026) :** un livre nouveau est ajouté **uniquement après confirmation par un appui**
sur « Ajouter à mes lectures » — pas d'ajout automatique au scan, pour éviter d'ajouter un livre scanné
par erreur.

## 2. Les mangas sont-ils scannables ? — Vérifié : oui

Test du 23/12/2026 sur **45 ISBN de mangas français** (One Piece, Naruto, L'Attaque des Titans, Blue Lock,
Dragon Ball, Chainsaw Man, My Hero Academia, Spy x Family, Demon Slayer, Jujutsu Kaisen ; éditeurs Glénat,
Kana, Pika, Kazé, Ki-oon, Kurokawa, Panini) :

- Les mangas publiés en France ont un **ISBN** (`978-2-…` ou `979-10-…`) imprimé en **code-barres EAN-13** au dos,
  comme les romans : le lecteur actuel (ZXing) les lit sans modification. Le petit code à 5 chiffres parfois
  collé à droite (prix) est ignoré.
- La difficulté n'est pas le scan mais **la base de données qui transforme l'ISBN en titre** :

| Catalogue | Mangas tirés du catalogue BnF (30) | Mangas tirés d'Open Library (15) | Romans BnF (6) |
|---|---|---|---|
| **BnF** (catalogue général, API SRU) | 30/30 | 11/15 | 6/6 |
| **Open Library** | 5/30 | 15/15 | 3/6 |
| **BnF + Open Library combinés** | **30/30** | **15/15** | **6/6** |
| Google Books | non testé : sans clé d'API, le quota anonyme partagé est épuisé (HTTP 429) | | |

Conclusions (mesure reproductible : `python tools/isbn_coverage.py`) :
- **Open Library seul est insuffisant** pour les mangas et les éditions françaises récentes (17 %).
- **La BnF** couvre très bien les livres publiés en France (dépôt légal), mangas compris ; ses rares absences
  sont de vieilles éditions ou des éditeurs belges (ex. premiers tomes Kana en `2-87129-…`).
- **Combiner BnF puis Open Library couvre 100 % de l'échantillon.** Google Books (avec une clé gratuite)
  servira de 3ᵉ recours, et la saisie manuelle de dernier recours.
- Les notices BnF donnent le **tome** (ex. « One Piece. 56 », « Blue Lock. 36 ») : on peut stocker
  **série + numéro de tome**, utile pour les mangas.

## 3. Décisions

- **Stephen King abandonné** sur `main` : suppression de `StephenKingApiClient`, `BookService` (catalogue),
  `IsbnLookupService` (logique de correspondance de titres), templates de liste/fiche liés à l'API.
  Code récupérable dans `backup/stephen-king`.
- **On garde** : le scan ZXing (caméra, photo, saisie manuelle), `Isbn` (validation, ISBN-10 → 13),
  la base H2 locale, le diagnostic client (`/api/client-log`), le tunnel Cloudflare et le profil https.
- **Identifiant d'un livre = ISBN-13.** Deux éditions différentes d'une même œuvre (poche / grand format)
  sont deux livres différents : c'est ce qui est scanné. (Regrouper par œuvre : voir « Plus tard ».)

## 4. Architecture cible

```
scan (navigateur, ZXing)
   │  ISBN-13
   ▼
POST /api/scan ──► LibraryService ── déjà lu ? ──oui──► réponse ALREADY_READ (rien ne change)
                        │ non
                        ▼
                 BookLookupService (chaîne de fournisseurs + cache)
                   1. BnfProvider          (catalogue.bnf.fr/api/SRU, sans clé)
                   2. OpenLibraryProvider  (openlibrary.org/isbn/…, sans clé)
                   3. GoogleBooksProvider  (clé d'API gratuite, optionnel)
                        │
                        ▼
                 réponse NEW_BOOK (métadonnées) ou NOT_FOUND
POST /api/library  ──► enregistre le livre lu
```

### Modèle de données

`ReadBook` (table `read_book`), clé = `isbn13` :

| Champ | Exemple |
|---|---|
| `isbn13` (PK) | `9782723478991` |
| `title` | One Piece |
| `authors` | Eiichirô Oda |
| `publisher` | Glénat |
| `publishedYear` | 2010 |
| `series` / `volume` | One Piece / 56 |
| `pageCount` | 192 |
| `coverUrl` | couverture Open Library ou Google Books |
| `source` | BNF, OPEN_LIBRARY, GOOGLE_BOOKS, MANUAL |
| `readAt` | date d'ajout (modifiable) |
| `note` (optionnel) | texte libre |

`BookMetadataCache` : réponses des catalogues mises en cache par ISBN (évite de réinterroger la BnF).

### Pages

| URL | Rôle |
|---|---|
| `/` → `/scan` | Page d'accueil = scanner (usage principal sur téléphone) |
| `/library` | Mes lectures : recherche, tri (date, titre, auteur), filtre par type/série, compteur |
| `/library/{isbn}` | Fiche : métadonnées, date de lecture modifiable, note, suppression |
| `/library/new?isbn=…` | Ajout manuel (livre non référencé) |

### API JSON

| Méthode | URL | Réponse |
|---|---|---|
| POST | `/api/scan` `{"isbn"}` | `{status: ALREADY_READ \| NEW_BOOK \| NOT_FOUND \| INVALID_ISBN, book, readAt}` |
| POST | `/api/library` `{"isbn"}` | livre ajouté (métadonnées reprises du cache) |
| DELETE | `/api/library/{isbn}` | retrait de mes lectures |

## 5. Lots de travail

Chaque lot = une branche `feature/<n°>-<sujet>` depuis `main`, testée, puis fusionnée sur demande.

### Lot 1 — Nettoyage : retrait de Stephen King
- Supprimer client/logique/templates Stephen King ; renommer le projet (`bookshelving`, package
  `com.example.bookshelving`) ; mettre à jour README.
- **Terminé quand** : l'appli démarre sans aucune référence à Stephen King, tests verts.

### Lot 2 — Recherche ISBN multi-sources
- Interface `BookMetadataProvider` ; implémentations `BnfProvider` (SRU, notice Dublin Core ou UNIMARC pour
  extraire titre, auteurs, éditeur, année, série/tome), `OpenLibraryProvider`, `GoogleBooksProvider`
  (activé seulement si `google-books.api-key` est renseignée).
- `BookLookupService` : interroge les fournisseurs dans l'ordre, fusionne (ex. titre BnF + couverture
  Open Library), met en cache, délais d'attente courts (5 s par source).
- **Tests** : tests unitaires avec réponses enregistrées (fichiers JSON/XML dans `src/test/resources`) pour
  un roman, un manga avec tome, un ISBN absent de la BnF, un ISBN inconnu partout.
- **Terminé quand** : l'échantillon de 45 mangas + 6 romans du §2 est reconnu à 100 % (test d'intégration
  manuel, script fourni dans `tools/`).

### Lot 3 — Mes lectures
- Entité `ReadBook` par ISBN, `LibraryService` (ajouter, retirer, est-déjà-lu, lister).
- Pages `/library`, `/library/{isbn}`, ajout manuel.
- **Décidé (24/12/2026) : base vierge.** Les lectures cochées dans la version Stephen King ne sont pas
  reprises ; pas de script de migration. Le fichier `data/reading.mv.db` existant peut être supprimé.
- **Terminé quand** : ajout, consultation, recherche, suppression fonctionnent ; tests du service.

### Lot 4 — Scan : « je connais / je ne connais pas »
- `/api/scan` renvoie `ALREADY_READ` / `NEW_BOOK` / `NOT_FOUND` / `INVALID_ISBN`.
- Retour visuel plein écran : **orange « Déjà lu »** (aucune action, reprise du scan après 2 s),
  **vert « Nouveau »** avec bouton d'ajout, **gris « Non référencé »** avec lien vers l'ajout manuel.
- Retour haptique distinct (1 vibration = nouveau, 2 = déjà lu) ; mode **scan en continu** pour enchaîner
  une pile de livres sans toucher l'écran.
- Anti-doublon : un même code lu plusieurs fois de suite n'est traité qu'une fois.
- **Tests** : test de bout en bout avec Chrome headless + caméra simulée (vidéo `.y4m` d'un code-barres,
  méthode déjà utilisée pour valider la version actuelle) : un ISBN déjà lu → « Déjà lu » et base
  inchangée ; un nouvel ISBN → « Nouveau » puis ajout.

### Lot 5 — Confort
- Couvertures en miniature dans la liste, regroupement par série (mangas : « One Piece — tomes 1-56, 3 manquants »).
- Export / import CSV de mes lectures (sauvegarde).

## 6. Plus tard : mise en ligne

Pour utiliser l'appli sans PC allumé :
- Hébergement avec **https obligatoire** (exigé par les navigateurs pour la caméra) : tout hébergeur
  moderne le fournit (Render, Fly.io, Railway, VPS + Caddy…).
- **Authentification indispensable** une fois en ligne (aujourd'hui l'appli n'a pas de mot de passe).
- Base **PostgreSQL** à la place de H2 fichier ; image Docker.
- Supprimer alors le tunnel Cloudflare et le profil https local, devenus inutiles.

## 7. Risques et parades

| Risque | Parade |
|---|---|
| API BnF lente ou indisponible | Délai court + bascule Open Library/Google + cache local |
| Livre absent de tous les catalogues (auto-édition, import) | Ajout manuel |
| Code-barres abîmé ou reflets | Photo, saisie manuelle de l'ISBN |
| Ancien livre sans code-barres (avant ~1985) ou ISBN-10 seul | Saisie manuelle (ISBN-10 converti automatiquement) |
| Quota Google Books sans clé | Clé d'API gratuite en configuration, fournisseur désactivé sinon |
| Caméra refusée par le navigateur | Déjà géré : https obligatoire (tunnel ou hébergement), diagnostic `/api/client-log` |
