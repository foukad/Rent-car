import 'package:material_ui/material_ui.dart';

import '../../api/session_controller.dart';
import '../../modeles/modeles.dart';
import '../commun/format.dart';
import '../commun/notifications_page.dart';
import '../commun/widgets.dart';
import 'reservation_client_page.dart';

class MesReservationsPage extends StatelessWidget {
  const MesReservationsPage({super.key});

  @override
  Widget build(BuildContext context) {
    final api = SessionScope.api(context);
    return Scaffold(
      appBar: AppBar(
        title: const Text('Mes réservations'),
        actions: [
          BoutonNotifications(
            client: true,
            ouvrirReservation: (context, id) =>
                Navigator.push(context, MaterialPageRoute(builder: (_) => ReservationClientPage(id: id))),
          ),
        ],
      ),
      body: Chargement<List<Reservation>>(
        charger: api.mesReservations,
        vide: 'Vous n\'avez pas encore de réservation.',
        construire: (context, liste, recharger) {
          final actives = liste.where((r) => r.statut.code == 'RESERVEE' || r.statut.code == 'EN_COURS').toList()
            ..sort((a, b) => a.dateDebut.compareTo(b.dateDebut));
          final passees = liste.where((r) => !actives.contains(r)).toList();
          return ListView(
            children: [
              if (actives.isNotEmpty) const _Titre('En cours et à venir'),
              for (final r in actives) _Tuile(r, recharger),
              if (passees.isNotEmpty) const _Titre('Historique'),
              for (final r in passees) _Tuile(r, recharger),
            ],
          );
        },
      ),
    );
  }
}

class _Titre extends StatelessWidget {
  const _Titre(this.texte);

  final String texte;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(16, 16, 16, 4),
    child: Text(texte, style: Theme.of(context).textTheme.titleSmall),
  );
}

class _Tuile extends StatelessWidget {
  const _Tuile(this.r, this.recharger);

  final Reservation r;
  final Future<void> Function() recharger;

  @override
  Widget build(BuildContext context) => Card(
    margin: const EdgeInsets.symmetric(horizontal: 16, vertical: 4),
    child: ListTile(
      title: Text(r.vehicule),
      subtitle: Text('${periode(r.dateDebut, r.dateFin)}\n${r.reference} · ${euros(r.montantTotal)}'),
      isThreeLine: true,
      trailing: PastilleReservation(r.statut, enRetard: r.enRetard),
      onTap: () async {
        final modifie = await Navigator.push<bool>(
          context,
          MaterialPageRoute(builder: (_) => ReservationClientPage(id: r.id)),
        );
        if (modifie == true) recharger();
      },
    ),
  );
}
