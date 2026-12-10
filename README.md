# Location Véhicules

Gestion d'une agence de location de **voitures et utilitaires**.

| Dossier | Contenu |
|---|---|
| [`backend/`](backend/) | API REST + back-office web · Java 21, Spring Boot 4.1, Spring Security (JWT), JPA, Thymeleaf, H2 / PostgreSQL |
| [`mobile/`](mobile/) | Application Flutter, deux profils : **client** (réserver, payer par carte, pré-autoriser la caution, notifications) et **gestionnaire** (tableau de bord, départs/retours avec états des lieux, PV et photos, caution, paiements, flotte) |

## Démarrage rapide

```bash
cd backend && ./mvnw spring-boot:run          # http://localhost:8080
cd mobile  && flutter pub get && flutter run   # émulateur Android
```

Comptes de démo : `gestionnaire@agence.fr` / `gestion123` · `marie.martin@example.com` / `client123`.

Détails dans [backend/README.md](backend/README.md) et [mobile/README.md](mobile/README.md).

## Démo en ligne

https://foukad.github.io/Rent-car/ : l'application Flutter en version web avec des données simulées
(boutons « Essayer en client » / « Essayer en gestionnaire »). Voir [mobile/README.md](mobile/README.md#version-web-de-démonstration-github-pages).

## Captures

| Client | Gestionnaire |
|---|---|
| ![Recherche](docs/captures/capture-client-recherche.png) | ![Tableau de bord mobile](docs/captures/capture-gestionnaire-tableau-de-bord.png) |
| ![Mes réservations](docs/captures/capture-client-reservations.png) | ![Contrat](docs/captures/capture-gestionnaire-contrat.png) |
| ![Paiement et caution](docs/captures/capture-client-paiement-caution.png) | ![État des lieux de départ](docs/captures/capture-gestionnaire-depart.png) |
|  | ![États des lieux et caution](docs/captures/capture-gestionnaire-etats-des-lieux.png) |
