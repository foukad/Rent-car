import 'package:material_ui/material_ui.dart';

import '../../api/session_controller.dart';
import '../../modeles/modeles.dart';
import '../commun/format.dart';
import '../commun/notifications_page.dart';
import '../commun/widgets.dart';
import 'depart_page.dart';
import 'reservation_gestion_page.dart';

class TableauDeBordPage extends StatelessWidget {
  const TableauDeBordPage({super.key});

  @override
  Widget build(BuildContext context) {
    final session = SessionScope.of(context);
    return Scaffold(
      appBar: AppBar(
        title: const Text('Tableau de bord'),
        actions: [
          BoutonNotifications(
            client: false,
            ouvrirReservation: (context, id) =>
                Navigator.push(context, MaterialPageRoute(builder: (_) => ReservationGestionPage(id: id))),
          ),
          BoutonDeconnexion(onDeconnexion: session.deconnecter),
        ],
      ),
      body: Chargement<TableauDeBord>(
        charger: session.api.tableauDeBord,
        construire: (context, t, recharger) {
          Future<void> ouvrir(Reservation r) async {
            await Navigator.push(context, MaterialPageRoute(builder: (_) => ReservationGestionPage(id: r.id)));
            recharger();
          }

          return ListView(
            padding: const EdgeInsets.only(bottom: 16),
            children: [
              Padding(
                padding: const EdgeInsets.all(12),
                child: GridView.count(
                  crossAxisCount: 2,
                  shrinkWrap: true,
                  physics: const NeverScrollableScrollPhysics(),
                  childAspectRatio: 1.9,
                  mainAxisSpacing: 8,
                  crossAxisSpacing: 8,
                  children: [
                    _Indicateur(
                      'Disponibles',
                      '${t.vehiculesDisponibles} / ${t.vehiculesTotal}',
                      Icons.check_circle_outline,
                      Colors.green,
                    ),
                    _Indicateur('Locations en cours', '${t.locationsEnCours}', Icons.key, Colors.orange),
                    _Indicateur('Encaissé ce mois', euros(t.chiffreAffairesMois), Icons.euro, Colors.indigo),
                    _Indicateur('Taux d\'occupation', '${t.tauxOccupation} %', Icons.pie_chart_outline, Colors.teal),
                    _Indicateur('Réservations à venir', '${t.reservationsAVenir}', Icons.event, Colors.blue),
                    _Indicateur(
                      'En maintenance',
                      '${t.vehiculesMaintenance}',
                      Icons.build_outlined,
                      Colors.amber.shade800,
                    ),
                  ],
                ),
              ),
              _Liste(
                titre: 'Départs du jour',
                vide: 'Aucun départ prévu aujourd\'hui.',
                reservations: t.departsDuJour,
                action: (r) => FilledButton.tonal(
                  onPressed: () async {
                    final ok = await Navigator.push<bool>(
                      context,
                      MaterialPageRoute(builder: (_) => DepartPage(reservation: r)),
                    );
                    if (ok == true) recharger();
                  },
                  child: const Text('Départ'),
                ),
                ouvrir: ouvrir,
              ),
              _Liste(
                titre: 'Retours attendus',
                vide: 'Aucun retour attendu.',
                reservations: t.retoursAttendus,
                action: (r) => PastilleReservation(r.statut, enRetard: r.enRetard),
                ouvrir: ouvrir,
              ),
            ],
          );
        },
      ),
    );
  }
}

class _Indicateur extends StatelessWidget {
  const _Indicateur(this.libelle, this.valeur, this.icone, this.couleur);

  final String libelle;
  final String valeur;
  final IconData icone;
  final Color couleur;

  @override
  Widget build(BuildContext context) => Card(
    margin: EdgeInsets.zero,
    child: Padding(
      padding: const EdgeInsets.all(12),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          Row(
            children: [
              Icon(icone, size: 18, color: couleur),
              const SizedBox(width: 6),
              Expanded(
                child: Text(libelle, style: Theme.of(context).textTheme.bodySmall, overflow: TextOverflow.ellipsis),
              ),
            ],
          ),
          const SizedBox(height: 6),
          FittedBox(
            child: Text(valeur, style: Theme.of(context).textTheme.titleLarge?.copyWith(fontWeight: FontWeight.bold)),
          ),
        ],
      ),
    ),
  );
}

class _Liste extends StatelessWidget {
  const _Liste({
    required this.titre,
    required this.vide,
    required this.reservations,
    required this.action,
    required this.ouvrir,
  });

  final String titre;
  final String vide;
  final List<Reservation> reservations;
  final Widget Function(Reservation) action;
  final void Function(Reservation) ouvrir;

  @override
  Widget build(BuildContext context) => Section(
    titre: '$titre (${reservations.length})',
    enfants: [
      if (reservations.isEmpty) Text(vide),
      for (final r in reservations)
        ListTile(
          contentPadding: EdgeInsets.zero,
          title: Text(r.vehicule),
          subtitle: Text('${r.client} · retour ${date(r.dateFin)}'),
          trailing: action(r),
          onTap: () => ouvrir(r),
        ),
    ],
  );
}
