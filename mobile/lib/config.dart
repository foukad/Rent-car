/// Adresse du backend Spring Boot.
///
/// Par défaut `http://10.0.2.2:8080`, l'adresse de la machine hôte vue depuis
/// l'émulateur Android. À surcharger au lancement :
///
/// ```
/// flutter run --dart-define=API_URL=http://192.168.1.20:8080   # téléphone réel sur le Wi-Fi
/// flutter run --dart-define=API_URL=http://localhost:8080      # simulateur iOS / web
/// ```
const String apiUrl = String.fromEnvironment('API_URL', defaultValue: 'http://10.0.2.2:8080');

/// Mode démonstration : `--dart-define=API_URL=demo` remplace le backend par
/// des données simulées en mémoire (utilisé pour la version GitHub Pages).
const bool modeDemo = apiUrl == 'demo';
