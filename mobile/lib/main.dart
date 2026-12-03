import 'package:flutter_localizations/flutter_localizations.dart' show GlobalWidgetsLocalizations;
import 'package:intl/date_symbol_data_local.dart';
import 'package:material_ui/material_ui.dart';

import 'api/session_controller.dart';
import 'modeles/modeles.dart';
import 'ui/auth/connexion_page.dart';
import 'ui/client/accueil_client.dart';
import 'ui/gestionnaire/accueil_gestionnaire.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await initializeDateFormatting('fr_FR');
  final session = SessionController();
  await session.restaurer();
  runApp(LocationApp(session: session));
}

class LocationApp extends StatelessWidget {
  const LocationApp({super.key, required this.session});

  final SessionController session;

  @override
  Widget build(BuildContext context) {
    return SessionScope(
      controller: session,
      child: MaterialApp(
        title: 'Location Véhicules',
        debugShowCheckedModeBanner: false,
        theme: _theme(Brightness.light),
        darkTheme: _theme(Brightness.dark),
        locale: const Locale('fr', 'FR'),
        supportedLocales: const [Locale('fr', 'FR')],
        localizationsDelegates: const [GlobalMaterialLocalizations.delegate, GlobalWidgetsLocalizations.delegate],
        home: const _Aiguillage(),
      ),
    );
  }

  static ThemeData _theme(Brightness b) => ThemeData(
    colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFF1F5FAD), brightness: b),
    inputDecorationTheme: const InputDecorationTheme(border: OutlineInputBorder()),
    cardTheme: const CardThemeData(elevation: 0.5),
  );
}

/// Une seule application, deux profils : l'écran d'accueil dépend du rôle du compte connecté.
class _Aiguillage extends StatelessWidget {
  const _Aiguillage();

  @override
  Widget build(BuildContext context) {
    final session = SessionScope.of(context).session;
    return switch (session?.role) {
      null => const ConnexionPage(),
      Role.client => const AccueilClient(),
      Role.gestionnaire => const AccueilGestionnaire(),
    };
  }
}
