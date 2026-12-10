import 'package:material_ui/material_ui.dart';
import 'package:url_launcher/url_launcher.dart';

import '../../api/session_controller.dart';
import '../../modeles/modeles.dart';
import 'format.dart';
import 'widgets.dart';

/// Ouvre la page de paiement du prestataire (Stripe Checkout) puis relit le résultat au retour.
/// Avec le prestataire simulé, le paiement est déjà confirmé et rien ne s'ouvre.
///
/// Renvoie `true` si l'opération a abouti (payée ou caution autorisée).
Future<bool> finaliserPaiement(BuildContext context, TransactionEnLigne t, {required bool client}) async {
  final messenger = ScaffoldMessenger.of(context);
  final api = SessionScope.api(context);
  var resultat = t;
  if (t.statut == StatutTransaction.enAttente && t.urlPaiement != null) {
    final ouvert = await launchUrl(Uri.parse(t.urlPaiement!), mode: LaunchMode.externalApplication);
    if (!ouvert || !context.mounted) return false;
    final verifier = await showDialog<bool>(
      context: context,
      barrierDismissible: false,
      builder: (context) => AlertDialog(
        title: Text(t.nature == NatureTransaction.caution ? 'Pré-autorisation en cours' : 'Paiement en cours'),
        content: const Text('Terminez l\'opération sur la page sécurisée qui vient de s\'ouvrir, puis revenez ici.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Plus tard')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('J\'ai terminé')),
        ],
      ),
    );
    if (verifier != true || !context.mounted) return false;
    final ok = await executer(context, () async => resultat = await api.actualiserTransaction(t.id, client: client));
    if (!ok) return false;
  }
  final message = switch (resultat.statut) {
    StatutTransaction.payee => 'Paiement de ${euros(resultat.montant)} confirmé.',
    StatutTransaction.autorisee => 'Caution de ${euros(resultat.montant)} pré-autorisée (non débitée).',
    StatutTransaction.enAttente => 'Opération pas encore confirmée. Réessayez dans un instant.',
    _ => 'Opération ${resultat.statut.libelle.toLowerCase()}.',
  };
  messenger.showSnackBar(SnackBar(content: Text(message)));
  return resultat.statut == StatutTransaction.payee || resultat.statut == StatutTransaction.autorisee;
}

/// Pré-autorisation (empreinte bancaire) de la caution : état, et actions selon le profil.
class SectionCaution extends StatelessWidget {
  const SectionCaution({super.key, required this.reservation, required this.client, required this.surModification});

  final Reservation reservation;
  final bool client;
  final VoidCallback surModification;

  bool get _peutPreautoriser =>
      (reservation.statut == StatutReservation.reservee || reservation.statut == StatutReservation.enCours) &&
      reservation.statutCaution != StatutTransaction.autorisee;

  Future<void> _preautoriser(BuildContext context) async {
    final api = SessionScope.api(context);
    TransactionEnLigne? t;
    final ok = await executer(context, () async => t = await api.preautoriserCaution(reservation.id, client: client));
    if (!ok || !context.mounted) return;
    await finaliserPaiement(context, t!, client: client);
    surModification();
  }

  Future<void> _regulariser(BuildContext context) async {
    final retenue = await showDialog<double>(
      context: context,
      builder: (_) => _DialogueRegularisation(reservation: reservation),
    );
    if (retenue == null || !context.mounted) return;
    final ok = await executer(
      context,
      () => SessionScope.api(context).regulariserCaution(reservation.id, retenue),
      succes: retenue == 0 ? 'Caution libérée.' : '${euros(retenue)} retenus, le reste de l\'empreinte est libéré.',
    );
    if (ok) surModification();
  }

  @override
  Widget build(BuildContext context) {
    final r = reservation;
    final statut = r.statutCaution;
    final transaction = r.transactions.where((t) => t.nature == NatureTransaction.caution).lastOrNull;
    return Section(
      titre: 'Caution par empreinte bancaire',
      enfants: [
        Ligne('Montant de la caution', euros(r.caution)),
        Ligne('Empreinte', statut == null ? 'Non demandée' : statut.libelle),
        if (statut == StatutTransaction.capturee && transaction?.montantCapture != null)
          Ligne('Retenu', euros(transaction!.montantCapture)),
        if (statut == StatutTransaction.autorisee)
          Text(
            client
                ? 'Le montant est bloqué sur votre carte mais pas débité. Il sera libéré après le retour du véhicule.'
                : 'Montant bloqué sur la carte du client, à régulariser au retour selon l\'état des lieux.',
            style: Theme.of(context).textTheme.bodySmall,
          ),
        if (statut == StatutTransaction.expiree)
          Text(
            'L\'empreinte a expiré chez la banque : une nouvelle pré-autorisation est nécessaire.',
            style: TextStyle(color: Theme.of(context).colorScheme.error),
          ),
        const SizedBox(height: 8),
        Wrap(
          spacing: 8,
          children: [
            if (_peutPreautoriser)
              FilledButton.tonalIcon(
                onPressed: () => _preautoriser(context),
                icon: const Icon(Icons.credit_card),
                label: Text(
                  statut == StatutTransaction.enAttente ? 'Reprendre la pré-autorisation' : 'Pré-autoriser la caution',
                ),
              ),
            if (!client && statut == StatutTransaction.autorisee)
              FilledButton.tonalIcon(
                onPressed: () => _regulariser(context),
                icon: const Icon(Icons.rule),
                label: const Text('Régulariser'),
              ),
          ],
        ),
      ],
    );
  }
}

class _DialogueRegularisation extends StatefulWidget {
  const _DialogueRegularisation({required this.reservation});

  final Reservation reservation;

  @override
  State<_DialogueRegularisation> createState() => _DialogueRegularisationState();
}

class _DialogueRegularisationState extends State<_DialogueRegularisation> {
  late final _retenue = TextEditingController(
    text: widget.reservation.retenueCautionProposee.toStringAsFixed(2).replaceAll('.', ','),
  );

  @override
  void dispose() {
    _retenue.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final r = widget.reservation;
    final termine = r.statut == StatutReservation.terminee;
    return AlertDialog(
      title: const Text('Régulariser la caution'),
      content: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Ligne('Empreinte', euros(r.cautionPreautorisee)),
          Ligne('Reste à payer', euros(r.resteAPayer)),
          const SizedBox(height: 8),
          if (termine)
            TextField(
              controller: _retenue,
              keyboardType: const TextInputType.numberWithOptions(decimal: true),
              decoration: const InputDecoration(
                labelText: 'Montant à retenir',
                suffixText: '€',
                helperText: 'Proposé : reste à payer (dommages, carburant…). 0 = tout libérer.',
              ),
            )
          else
            const Text('La location n\'est pas terminée : seule la libération complète est possible.'),
        ],
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: const Text('Annuler')),
        if (termine)
          FilledButton(
            onPressed: () {
              final v = double.tryParse(_retenue.text.replaceAll(',', '.'));
              if (v != null && v >= 0) Navigator.pop(context, v);
            },
            child: const Text('Valider'),
          )
        else
          FilledButton(onPressed: () => Navigator.pop(context, 0.0), child: const Text('Libérer')),
      ],
    );
  }
}
