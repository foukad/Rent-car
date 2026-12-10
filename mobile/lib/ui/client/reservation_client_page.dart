import 'package:material_ui/material_ui.dart';

import '../../api/session_controller.dart';
import '../../modeles/modeles.dart';
import '../commun/etat_des_lieux.dart';
import '../commun/format.dart';
import '../commun/paiement.dart';
import '../commun/widgets.dart';

/// Détail d'une réservation du client, avec annulation tant que le véhicule n'est pas parti.
class ReservationClientPage extends StatefulWidget {
  const ReservationClientPage({super.key, required this.id});

  final int id;

  @override
  State<ReservationClientPage> createState() => _ReservationClientPageState();
}

class _ReservationClientPageState extends State<ReservationClientPage> {
  final _cle = GlobalKey<ChargementState<Reservation>>();
  bool _modifie = false;

  Future<void> _annuler(Reservation r) async {
    if (!await confirmer(
      context,
      'Annuler la réservation ?',
      '${r.vehicule}, ${periode(r.dateDebut, r.dateFin)}.',
      ok: 'Annuler la réservation',
    )) {
      return;
    }
    if (!mounted) return;
    final ok = await executer(
      context,
      () => SessionScope.api(context).annulerMaReservation(r.id),
      succes: 'Réservation annulée.',
    );
    if (ok) {
      _modifie = true;
      _cle.currentState?.recharger();
    }
  }

  Future<void> _payer(Reservation r) async {
    final api = SessionScope.api(context);
    TransactionEnLigne? t;
    if (!await executer(context, () async => t = await api.payerEnLigne(r.id, client: true))) return;
    if (!mounted) return;
    await finaliserPaiement(context, t!, client: true);
    _modifie = true;
    _cle.currentState?.recharger();
  }

  void _recharger() {
    _modifie = true;
    _cle.currentState?.recharger();
  }

  @override
  Widget build(BuildContext context) {
    return PopScope(
      canPop: false,
      onPopInvokedWithResult: (didPop, _) {
        if (!didPop) Navigator.pop(context, _modifie);
      },
      child: Scaffold(
        appBar: AppBar(title: const Text('Ma réservation')),
        body: Chargement<Reservation>(
          key: _cle,
          charger: () => SessionScope.api(context).maReservation(widget.id),
          construire: (context, r, _) => ListView(
            padding: const EdgeInsets.symmetric(vertical: 8),
            children: [
              Section(
                titre: r.vehicule,
                enfants: [
                  Row(
                    children: [
                      Text(r.reference),
                      const Spacer(),
                      PastilleReservation(r.statut, enRetard: r.enRetard),
                    ],
                  ),
                  const SizedBox(height: 8),
                  Ligne('Départ', date(r.dateDebut)),
                  Ligne('Retour prévu', date(r.dateFin)),
                  if (r.dateRetourEffective != null) Ligne('Rendu le', date(r.dateRetourEffective)),
                  if (r.kmParcourus != null) Ligne('Kilomètres parcourus', km(r.kmParcourus)),
                ],
              ),
              Section(
                titre: 'Montants',
                enfants: [
                  Ligne('Location (${r.jours} j × ${euros(r.tarifJournalier)})', euros(r.montantPrevu)),
                  if (r.fraisRetard > 0) Ligne('Frais de retard', euros(r.fraisRetard)),
                  if (r.fraisKilometrage > 0) Ligne('Kilomètres supplémentaires', euros(r.fraisKilometrage)),
                  if (r.fraisDommages > 0) Ligne('Dommages', euros(r.fraisDommages)),
                  if (r.fraisCarburant > 0) Ligne('Carburant manquant', euros(r.fraisCarburant)),
                  const Divider(),
                  Ligne('Total', euros(r.montantTotal), gras: true),
                  Ligne('Déjà réglé', euros(r.montantRegle)),
                  Ligne('Reste à payer', euros(r.resteAPayer), gras: true),
                  if (r.statut != StatutReservation.annulee && (r.resteAPayer ?? 0) > 0) ...[
                    const SizedBox(height: 8),
                    FilledButton.icon(
                      onPressed: () => _payer(r),
                      icon: const Icon(Icons.credit_card),
                      label: Text('Payer ${euros(r.resteAPayer)} par carte'),
                    ),
                  ],
                ],
              ),
              if (r.statut != StatutReservation.annulee || r.statutCaution != null)
                SectionCaution(reservation: r, client: true, surModification: _recharger),
              SectionEtatsDesLieux(reservation: r, client: true),
              if (r.paiements.isNotEmpty)
                Section(
                  titre: 'Paiements',
                  enfants: [
                    for (final p in r.paiements) Ligne('${p.type.libelle} · ${dateHeure(p.date)}', euros(p.montant)),
                  ],
                ),
              if (r.statut == StatutReservation.reservee)
                Padding(
                  padding: const EdgeInsets.all(16),
                  child: OutlinedButton.icon(
                    onPressed: () => _annuler(r),
                    icon: const Icon(Icons.cancel_outlined),
                    label: const Text('Annuler la réservation'),
                    style: OutlinedButton.styleFrom(
                      foregroundColor: Theme.of(context).colorScheme.error,
                      minimumSize: const Size.fromHeight(46),
                    ),
                  ),
                ),
            ],
          ),
        ),
      ),
    );
  }
}
