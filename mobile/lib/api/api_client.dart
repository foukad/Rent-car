import 'dart:async';
import 'dart:convert';

import 'package:http/http.dart' as http;

import '../config.dart';
import 'api_exception.dart';
import 'demo_backend.dart';

/// Client HTTP minimal : ajoute le jeton, encode le JSON et traduit les erreurs.
class ApiClient {
  ApiClient({http.Client? http, String? baseUrl}) : _http = http ?? _creerClient(), _baseUrl = baseUrl ?? apiUrl;

  static http.Client _creerClient() => modeDemo ? creerClientDemo() : http.Client();

  final http.Client _http;
  final String _baseUrl;

  /// Jeton JWT de la session en cours.
  String? jeton;

  /// Appelé quand le serveur refuse le jeton (expiré ou révoqué).
  void Function()? surJetonRefuse;

  Future<dynamic> get(String chemin, {Map<String, String>? params}) => _envoyer('GET', chemin, params: params);

  Future<dynamic> post(String chemin, [Object? corps]) => _envoyer('POST', chemin, corps: corps);

  Future<dynamic> put(String chemin, Object corps) => _envoyer('PUT', chemin, corps: corps);

  Future<dynamic> delete(String chemin) => _envoyer('DELETE', chemin);

  /// Envoi d'un fichier (PV en PDF, photo) en multipart/form-data, champ « fichier ».
  Future<dynamic> envoyerFichier(String chemin, List<int> octets, String nomFichier) {
    final requete = http.MultipartRequest('POST', _uri(chemin))
      ..files.add(http.MultipartFile.fromBytes('fichier', octets, filename: nomFichier));
    return _executer(requete, delai: const Duration(seconds: 60));
  }

  Uri _uri(String chemin, [Map<String, String>? params]) =>
      Uri.parse('${modeDemo ? 'https://demo.local' : _baseUrl}$chemin').replace(queryParameters: params);

  Future<dynamic> _envoyer(String methode, String chemin, {Map<String, String>? params, Object? corps}) {
    final requete = http.Request(methode, _uri(chemin, params))
      ..headers['Content-Type'] = 'application/json; charset=utf-8';
    if (corps != null) requete.body = jsonEncode(corps);
    return _executer(requete);
  }

  Future<dynamic> _executer(http.BaseRequest requete, {Duration delai = const Duration(seconds: 15)}) async {
    requete.headers['Accept'] = 'application/json';
    if (jeton != null) requete.headers['Authorization'] = 'Bearer $jeton';

    final http.Response reponse;
    try {
      reponse = await http.Response.fromStream(await _http.send(requete).timeout(delai));
    } on TimeoutException {
      throw ApiException(0, 'Le serveur ne répond pas ($_baseUrl).');
    } catch (_) {
      throw ApiException(0, 'Impossible de joindre le serveur ($_baseUrl).');
    }

    final texte = utf8.decode(reponse.bodyBytes);
    final json = texte.isEmpty ? null : _decoder(texte);
    if (reponse.statusCode >= 200 && reponse.statusCode < 300) return json;

    if (reponse.statusCode == 401 && jeton != null) surJetonRefuse?.call();
    throw _erreur(reponse.statusCode, json);
  }

  static dynamic _decoder(String texte) {
    try {
      return jsonDecode(texte);
    } on FormatException {
      return null;
    }
  }

  static ApiException _erreur(int statut, dynamic json) {
    if (json is Map<String, dynamic>) {
      final erreurs =
          (json['erreurs'] as Map<String, dynamic>?)?.map((k, v) => MapEntry(k, v.toString())) ??
          const <String, String>{};
      final message = (json['detail'] ?? json['title'] ?? 'Erreur $statut').toString();
      return ApiException(statut, message, erreurs: erreurs);
    }
    return ApiException(statut, switch (statut) {
      401 => 'Session expirée, reconnectez-vous.',
      403 => 'Accès refusé pour ce compte.',
      _ => 'Erreur du serveur ($statut).',
    });
  }
}
