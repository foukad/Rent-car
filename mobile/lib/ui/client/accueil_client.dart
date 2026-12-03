import 'package:material_ui/material_ui.dart';

import 'mes_reservations_page.dart';
import 'profil_page.dart';
import 'recherche_page.dart';

/// Application client : réserver, suivre ses réservations, voir son profil.
class AccueilClient extends StatefulWidget {
  const AccueilClient({super.key});

  @override
  State<AccueilClient> createState() => _AccueilClientState();
}

class _AccueilClientState extends State<AccueilClient> {
  int _onglet = 0;

  /// Change à chaque nouvelle réservation pour forcer le rechargement de la liste.
  int _version = 0;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: IndexedStack(
        index: _onglet,
        children: [
          RecherchePage(
            surReservation: () => setState(() {
              _version++;
              _onglet = 1;
            }),
          ),
          MesReservationsPage(key: ValueKey(_version)),
          const ProfilPage(),
        ],
      ),
      bottomNavigationBar: NavigationBar(
        selectedIndex: _onglet,
        onDestinationSelected: (i) => setState(() => _onglet = i),
        destinations: const [
          NavigationDestination(icon: Icon(Icons.search), label: 'Réserver'),
          NavigationDestination(
            icon: Icon(Icons.event_note_outlined),
            selectedIcon: Icon(Icons.event_note),
            label: 'Mes réservations',
          ),
          NavigationDestination(icon: Icon(Icons.person_outline), selectedIcon: Icon(Icons.person), label: 'Profil'),
        ],
      ),
    );
  }
}
