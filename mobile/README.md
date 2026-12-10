# Location Véhicules · application mobile

Une seule application Flutter (Android, iOS, web) avec **deux profils** : l'écran d'accueil
dépend du rôle du compte connecté (jeton JWT émis par le backend Spring Boot).

| Profil | Écrans |
|---|---|
| **Client** | Recherche des véhicules libres (dates, voiture / utilitaire, prix total estimé) · confirmation et réservation · mes réservations (en cours, à venir, historique) avec détail des montants et paiements · annulation tant que le véhicule n'est pas parti · profil · création de compte |
| **Gestionnaire** | Tableau de bord (disponibilité, locations en cours, encaissements du mois, occupation, départs du jour avec bouton « Départ », retours attendus) · réservations filtrées par statut et recherche · contrat : départ, retour (km, date, dommages, état, mise en maintenance → calcul des frais par le serveur), paiements (acompte, solde, caution, restitution), annulation · flotte : statut de chaque véhicule (disponible, maintenance, hors service) |

## Prérequis

- Flutter 3.50 ou plus récent (`flutter --version`)
- Le backend `location-vehicules` démarré (`./mvnw spring-boot:run`)

## Lancer

```bash
flutter pub get

# Émulateur Android (10.0.2.2 = la machine hôte, valeur par défaut)
flutter run

# Simulateur iOS ou Chrome
flutter run --dart-define=API_URL=http://localhost:8080
flutter run -d chrome --dart-define=API_URL=http://localhost:8080

# Téléphone réel sur le même Wi-Fi que le PC
flutter run --dart-define=API_URL=http://192.168.1.20:8080
```

Comptes de démonstration (profil `dev` du backend) :

| Rôle | E-mail | Mot de passe |
|---|---|---|
| Gestionnaire | `gestionnaire@agence.fr` | `gestion123` |
| Client | `marie.martin@example.com` | `client123` |
| Client | `karim.benali@example.com` | `client123` |

## Version web de démonstration (GitHub Pages)

`--dart-define=API_URL=demo` remplace le backend par un backend simulé dans le navigateur
(`lib/api/demo_backend.dart` : mêmes endpoints, mêmes JSON, mêmes règles tarifaires). L'écran de
connexion affiche alors deux boutons « Essayer en client » / « Essayer en gestionnaire ». Les
données repartent de zéro à chaque rechargement.

```bash
flutter run -d chrome --dart-define=API_URL=demo
```

Le workflow `.github/workflows/pages.yml` la publie à chaque push sur `main` touchant `mobile/`,
à l'adresse `https://<compte>.github.io/<dépôt>/`. Réglage à faire une fois dans le dépôt :
**Settings › Pages › Build and deployment › Source = GitHub Actions**.

GitHub Pages ne sert que des fichiers statiques : le backend Spring Boot doit être hébergé
ailleurs (Render, Railway, Fly.io…) pour une vraie version en ligne ; il suffit alors de remplacer
`demo` par son URL `https://…` dans le workflow (et d'autoriser l'origine `github.io` en CORS).

## Construire

```bash
flutter build apk --dart-define=API_URL=https://api.mon-agence.fr
flutter build ipa --dart-define=API_URL=https://api.mon-agence.fr
```

Pour la production : servir l'API en **HTTPS**, puis retirer `usesCleartextTraffic`
(`android/app/src/main/AndroidManifest.xml`) et `NSAllowsArbitraryLoads` (`ios/Runner/Info.plist`),
qui n'autorisent le HTTP que pour le développement. Changer aussi l'identifiant `com.agence.location_mobile`.

## Tests

```bash
flutter analyze
flutter test
```

## Structure (repères pour un développeur Java)

```
lib/
├── config.dart                 URL de l'API (--dart-define=API_URL)
├── main.dart                   Thème, français, aiguillage selon le rôle
├── api/
│   ├── api_client.dart         ≈ RestClient : jeton Bearer, JSON, erreurs ProblemDetail → ApiException
│   ├── location_api.dart       Un appel par endpoint REST
│   └── session_controller.dart Connexion, inscription, déconnexion, session mémorisée (shared_preferences)
├── modeles/modeles.dart        ≈ les records DTO du backend (fromJson)
└── ui/
    ├── auth/                   Connexion, création de compte
    ├── client/                 Recherche, confirmation, mes réservations, profil
    ├── gestionnaire/           Tableau de bord, réservations, contrat, départ et retour (états des lieux), flotte
    └── commun/                 Formats, pastilles, chargement ; états des lieux (saisie, PV, photos),
                                paiement CB et caution (Stripe Checkout), notifications
```

Pas de framework d'état externe : un `ChangeNotifier` (la session) exposé par un `InheritedNotifier`,
et des `FutureBuilder` pour les écrans. Les règles de gestion restent côté serveur ; l'application
affiche les messages d'erreur renvoyés par l'API (dates en conflit, permis trop récent…).

## États des lieux, paiement et notifications

- **Gestionnaire** : le bouton « Départ » ouvre l'état des lieux (compteur, jauge, propreté, dommages) avant la
  remise des clés. Le retour reprend les dommages du départ ; on marque ceux qui sont nouveaux. Depuis le contrat :
  déposer le PV signé (PDF, `file_picker`), ajouter des photos (appareil photo ou galerie, `image_picker`),
  pré-autoriser puis régulariser la caution (retenue proposée = reste à payer), encaisser par CB en ligne.
- **Client** : payer le reste par carte, pré-autoriser sa caution (à partir de la veille du départ), consulter les
  états des lieux et le PV, notifications (cloche dans « Mes réservations »).
- Le paiement s'ouvre dans le navigateur (`url_launcher`) sur la page Stripe ; au retour, « J'ai terminé » relit le
  résultat. Avec le prestataire simulé du backend ou la démo, il est accepté immédiatement.
- iOS : `NSCameraUsageDescription` et `NSPhotoLibraryUsageDescription` sont déclarés dans `Info.plist`.
