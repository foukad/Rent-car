/// Erreur renvoyée par l'API au format `application/problem+json`.
class ApiException implements Exception {
  ApiException(this.statut, this.message, {this.erreurs = const {}});

  final int statut;
  final String message;

  /// Erreurs de validation par champ (réponse 400).
  final Map<String, String> erreurs;

  bool get nonAuthentifie => statut == 401;

  @override
  String toString() {
    if (erreurs.isEmpty) return message;
    return '$message\n${erreurs.entries.map((e) => '• ${e.key} : ${e.value}').join('\n')}';
  }
}
