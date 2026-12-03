import 'package:material_ui/material_ui.dart';

import 'flotte_page.dart';
import 'reservations_page.dart';
import 'tableau_de_bord_page.dart';

/// Application gestionnaire : pilotage de l'agence.
class AccueilGestionnaire extends StatefulWidget {
  const AccueilGestionnaire({super.key});

  @override
  State<AccueilGestionnaire> createState() => _AccueilGestionnaireState();
}

class _AccueilGestionnaireState extends State<AccueilGestionnaire> {
  int _onglet = 0;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      // Chaque onglet est reconstruit à l'affichage pour montrer des données à jour.
      body: switch (_onglet) {
        0 => const TableauDeBordPage(),
        1 => const ReservationsPage(),
        _ => const FlottePage(),
      },
      bottomNavigationBar: NavigationBar(
        selectedIndex: _onglet,
        onDestinationSelected: (i) => setState(() => _onglet = i),
        destinations: const [
          NavigationDestination(
            icon: Icon(Icons.dashboard_outlined),
            selectedIcon: Icon(Icons.dashboard),
            label: 'Tableau de bord',
          ),
          NavigationDestination(
            icon: Icon(Icons.assignment_outlined),
            selectedIcon: Icon(Icons.assignment),
            label: 'Réservations',
          ),
          NavigationDestination(icon: Icon(Icons.garage_outlined), selectedIcon: Icon(Icons.garage), label: 'Flotte'),
        ],
      ),
    );
  }
}
