import 'package:material_ui/material_ui.dart';

import '../../api/session_controller.dart';
import '../../modeles/modeles.dart';
import '../commun/format.dart';
import '../commun/widgets.dart';
import 'reservation_gestion_page.dart';

class ReservationsPage extends StatefulWidget {
  const ReservationsPage({super.key});

  @override
  State<ReservationsPage> createState() => _ReservationsPageState();
}

class _ReservationsPageState extends State<ReservationsPage> {
  StatutReservation? _filtre = StatutReservation.reservee;
  String _recherche = '';

  @override
  Widget build(BuildContext context) {
    final api = SessionScope.api(context);
    return Scaffold(
      appBar: AppBar(
        title: const Text('Réservations'),
        bottom: PreferredSize(
          preferredSize: const Size.fromHeight(108),
          child: Column(
            children: [
              Padding(
                padding: const EdgeInsets.symmetric(horizontal: 12),
                child: TextField(
                  decoration: const InputDecoration(
                    hintText: 'Client, véhicule ou référence',
                    prefixIcon: Icon(Icons.search),
                    isDense: true,
                  ),
                  onChanged: (v) => setState(() => _recherche = v.trim().toLowerCase()),
                ),
              ),
              SizedBox(
                height: 56,
                child: ListView(
                  scrollDirection: Axis.horizontal,
                  padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
                  children: [
                    for (final s in [null, ...StatutReservation.values])
                      Padding(
                        padding: const EdgeInsets.only(right: 8),
                        child: ChoiceChip(
                          label: Text(s?.libelle ?? 'Toutes'),
                          selected: _filtre == s,
                          onSelected: (_) => setState(() => _filtre = s),
                        ),
                      ),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
      body: Chargement<List<Reservation>>(
        key: ValueKey(_filtre),
        charger: () => api.reservations(statut: _filtre),
        vide: 'Aucune réservation.',
        construire: (context, liste, recharger) {
          final filtrees = _recherche.isEmpty
              ? liste
              : liste
                    .where((r) => '${r.client} ${r.vehicule} ${r.reference}'.toLowerCase().contains(_recherche))
                    .toList();
          return ListView.separated(
            physics: const AlwaysScrollableScrollPhysics(),
            itemCount: filtrees.length,
            separatorBuilder: (_, _) => const Divider(height: 1),
            itemBuilder: (context, i) {
              final r = filtrees[i];
              return ListTile(
                title: Text('${r.client} · ${r.vehicule}'),
                subtitle: Text('${r.reference} · ${periode(r.dateDebut, r.dateFin)}'),
                trailing: PastilleReservation(r.statut, enRetard: r.enRetard),
                onTap: () async {
                  await Navigator.push(context, MaterialPageRoute(builder: (_) => ReservationGestionPage(id: r.id)));
                  recharger();
                },
              );
            },
          );
        },
      ),
    );
  }
}
