# Location Véhicules

Application de gestion d'une agence de location de **voitures et utilitaires** :
flotte, clients, réservations, contrats (départ / retour), paiements et tableau de bord.

**Stack** : Java 21 · Spring Boot 4.1 · Spring Data JPA (Hibernate) · Thymeleaf · H2 (dev) / PostgreSQL · Maven

## Démarrer

```bash
./mvnw spring-boot:run
```

Puis ouvrir <http://localhost:8080> et se connecter avec `gestionnaire@agence.fr` / `gestion123`. Le profil `dev` (par défaut) utilise une base H2 en mémoire
et charge un jeu de démonstration (7 véhicules, 3 clients, 3 réservations).
Console H2 : <http://localhost:8080/h2-console> (JDBC URL `jdbc:h2:mem:location`, utilisateur `sa`).

### Avec PostgreSQL

```bash
DB_URL=jdbc:postgresql://localhost:5432/location DB_USER=location DB_PASSWORD=secret \
  ./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres
```

Le schéma est créé/mis à jour par Hibernate (`ddl-auto: update`). Pour la production,
passer à des migrations Flyway ou Liquibase.

### Tests

```bash
./mvnw test
```

## Fonctionnalités

| Domaine | Ce qui est géré |
|---|---|
| Flotte | Voitures et utilitaires (volume m³), carburant, kilométrage, tarif journalier, caution, statut (disponible, loué, maintenance, hors service) |
| Clients | Coordonnées, n° et date de permis, recherche, historique des locations |
| Réservations | Recherche des véhicules libres sur une période, contrôle anti-chevauchement, ancienneté de permis, tarif figé à la réservation |
| Contrat | Départ (remise des clés, km de départ) puis retour (km, date, état, dommages, mise en maintenance) |
| Facturation | Frais de retard majorés, kilomètres au-delà du forfait, dommages ; acomptes, solde, dépôt et restitution de caution |
| Tableau de bord | Disponibilité, locations en cours, départs du jour, retours attendus / en retard, encaissements du mois, taux d'occupation |

## Règles de gestion

Paramétrables dans `application.yml` (préfixe `location`) :

| Paramètre | Défaut | Rôle |
|---|---|---|
| `km-inclus-par-jour` | 200 | Kilomètres inclus par jour facturé |
| `prix-km-supplementaire` | 0,25 € | Prix de chaque km au-delà du forfait |
| `majoration-retard` | 1,5 | Coefficient appliqué au tarif journalier par jour de retard |
| `annees-permis-voiture` | 1 | Ancienneté de permis minimale (voiture) |
| `annees-permis-utilitaire` | 2 | Ancienneté de permis minimale (utilitaire) |

- **Jours facturés** : différence entre les dates (du 3 au 5 = 2 jours), minimum 1 jour.
- **Disponibilité** : une réservation « Réservée » ou « En cours » bloque le véhicule du jour de départ
  au jour de retour inclus. Un véhicule en maintenance ou hors service n'est pas réservable.
- **Concurrence** : la réservation pose un verrou pessimiste sur le véhicule, deux réservations
  simultanées ne peuvent donc pas passer le contrôle de chevauchement ensemble.
- Le statut « Loué » d'un véhicule est piloté uniquement par les départs et retours.
- Un véhicule avec historique n'est jamais supprimé : il passe « hors service ».

## Sécurité et applications mobiles

Spring Security avec deux chaînes :

- **Back-office web** : formulaire de connexion, réservé au rôle `GESTIONNAIRE`.
- **API `/api/**`** : sans session, jeton **JWT** (HS256) à envoyer dans `Authorization: Bearer <jeton>`.

| Rôle | Accès API |
|---|---|
| public | `POST /api/auth/connexion`, `POST /api/auth/inscription`, `GET /api/vehicules/disponibles` |
| `CLIENT` | `/api/moi/**` (uniquement ses propres données) |
| `GESTIONNAIRE` | tout le reste |

Comptes de démo (profil `dev`) : `gestionnaire@agence.fr` / `gestion123`, `marie.martin@example.com` / `client123`,
`karim.benali@example.com` / `client123`.

En production, définir :

| Variable | Rôle |
|---|---|
| `JWT_SECRET` | Clé de signature des jetons, 32 caractères minimum (obligatoire, la valeur par défaut est publique) |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Crée le premier gestionnaire au démarrage s'il n'en existe aucun |

Les applications mobiles (client et gestionnaire, une seule app Flutter) sont dans le projet `location_mobile`.

## API REST

Erreurs au format `application/problem+json` (404 introuvable, 409 règle de gestion, 400 validation).

| Méthode | Chemin | Description |
|---|---|---|
| GET | `/api/vehicules` | Liste de la flotte |
| GET | `/api/vehicules/disponibles?debut=2026-12-10&fin=2026-12-12&type=UTILITAIRE` | Véhicules libres sur une période |
| GET/POST | `/api/vehicules`, GET/PUT/DELETE `/api/vehicules/{id}` | CRUD véhicule |
| GET | `/api/vehicules/{id}/reservations` | Historique d'un véhicule |
| GET | `/api/clients?q=martin` | Recherche de clients |
| GET/POST | `/api/clients`, GET/PUT/DELETE `/api/clients/{id}` | CRUD client |
| GET | `/api/reservations?statut=EN_COURS` | Liste des réservations |
| POST | `/api/reservations` | Créer une réservation |
| POST | `/api/reservations/{id}/depart` | Départ du véhicule |
| POST | `/api/reservations/{id}/retour` | Retour et calcul des frais |
| POST | `/api/reservations/{id}/annulation` | Annuler |
| POST | `/api/reservations/{id}/paiements` | Enregistrer un paiement |
| GET | `/api/tableau-de-bord` | Indicateurs |
| POST | `/api/auth/connexion` | `{"email","motDePasse"}` → `{"jeton","expireLe","role","nom","email","clientId"}` |
| POST | `/api/auth/inscription` | Crée la fiche client et le compte (rattache une fiche existante si e-mail et permis concordent) |
| POST | `/api/auth/renouvellement` | Nouveau jeton pour un utilisateur connecté |
| GET | `/api/moi` | Profil du client connecté |
| GET/POST | `/api/moi/reservations` | Ses réservations / réserver (`{"vehiculeId","dateDebut","dateFin","notes"}`) |
| GET | `/api/moi/reservations/{id}` | Détail (404 si la réservation n'est pas la sienne) |
| POST | `/api/moi/reservations/{id}/annulation` | Annuler tant que le véhicule n'est pas parti |

Exemple (gestionnaire) :

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/auth/connexion -H 'Content-Type: application/json' \
  -d '{"email":"gestionnaire@agence.fr","motDePasse":"gestion123"}' | jq -r .jeton)
H="Authorization: Bearer $TOKEN"

curl -X POST localhost:8080/api/reservations -H "$H" -H 'Content-Type: application/json' \
  -d '{"clientId":1,"vehiculeId":2,"dateDebut":"2026-12-10","dateFin":"2026-12-12"}'

curl -X POST localhost:8080/api/reservations/4/retour -H "$H" -H 'Content-Type: application/json' \
  -d '{"kmRetour":41800,"dateRetour":"2026-12-13","fraisDommages":0,"etatRetour":"RAS","mettreEnMaintenance":false}'
```

## Structure

```
src/main/java/com/agence/location
├── domain/        Entités JPA et énumérations
├── repository/    Spring Data JPA (requêtes de disponibilité, indicateurs)
├── service/       Règles de gestion (réservation, contrat, tarifs, tableau de bord)
├── config/        Propriétés tarifaires, horloge, données de démo
├── securite/      Spring Security, JWT, comptes utilisateurs, inscription
└── web/
    ├── api/       Contrôleurs REST + DTO + gestion des erreurs
    └── ui/        Contrôleurs Thymeleaf
```

## Pistes d'évolution

- Paiement en ligne de l'acompte depuis l'application client, notifications push
- Réservation à l'heure (enchaînements le même jour), options (siège bébé, conducteur additionnel)
- Contrat et facture PDF, envoi par e-mail
- Migrations Flyway, Docker Compose avec PostgreSQL
