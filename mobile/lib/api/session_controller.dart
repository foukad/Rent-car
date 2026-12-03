import 'dart:convert';

import 'package:material_ui/material_ui.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../modeles/modeles.dart';
import 'api_client.dart';
import 'location_api.dart';

/// Session de l'utilisateur connecté, conservée entre deux lancements de l'application.
class SessionController extends ChangeNotifier {
  SessionController({ApiClient? client}) : _client = client ?? ApiClient() {
    api = LocationApi(_client);
    _client.surJetonRefuse = deconnecter;
  }

  static const _cle = 'session';

  final ApiClient _client;
  late final LocationApi api;

  Session? _session;
  bool _charge = false;

  Session? get session => _session;
  bool get charge => _charge;

  Future<void> restaurer() async {
    try {
      final prefs = await SharedPreferences.getInstance();
      final texte = prefs.getString(_cle);
      if (texte != null) {
        final s = Session.fromJson(jsonDecode(texte) as Map<String, dynamic>);
        if (!s.expiree) _ouvrir(s);
      }
    } catch (_) {
      // Session illisible : on repart de l'écran de connexion.
    }
    _charge = true;
    notifyListeners();
  }

  Future<void> connecter(String email, String motDePasse) async {
    await _memoriser(await api.connexion(email.trim(), motDePasse));
  }

  Future<void> inscrire(Map<String, dynamic> donnees) async {
    await _memoriser(await api.inscription(donnees));
  }

  Future<void> deconnecter() async {
    _session = null;
    _client.jeton = null;
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.remove(_cle);
  }

  Future<void> _memoriser(Session s) async {
    _ouvrir(s);
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString(_cle, jsonEncode(s.toJson()));
  }

  void _ouvrir(Session s) {
    _session = s;
    _client.jeton = s.jeton;
  }
}

/// Donne accès à la session depuis n'importe quel écran : `SessionScope.of(context)`.
class SessionScope extends InheritedNotifier<SessionController> {
  const SessionScope({super.key, required SessionController controller, required super.child})
    : super(notifier: controller);

  static SessionController of(BuildContext context) =>
      context.dependOnInheritedWidgetOfExactType<SessionScope>()!.notifier!;

  /// Sans abonnement aux changements (pour les appels dans les callbacks).
  static LocationApi api(BuildContext context) => context.getInheritedWidgetOfExactType<SessionScope>()!.notifier!.api;
}
