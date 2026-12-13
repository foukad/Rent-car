import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../../api/session_controller.dart';
import '../../modeles/modeles.dart';
import '../commun/format.dart';
import '../commun/widgets.dart';
import '../commun/etat_des_lieux.dart';
import '../commun/paiement.dart';
import 'depart_page.dart';
import 'retour_page.dart';

/// Contrat de location : départ, retour, paiements, annulation.
class ReservationGestionPage extends StatefulWidget {
  const ReservationGestionPage({super.key, required this.id});

  final int id;

  @override
  State<ReservationGestionPage> createState() => _ReservationGestionPageState();
}

class _ReservationGestionPageState extends State<ReservationGestionPage> {
  final _cle = GlobalKey<ChargementState<Reservation>>();

  void _recharger() => _cle.currentState?.recharger();

  Future<void> _depart(Reservation r) async {
    final ok = await Navigator.push<bool>(context, MaterialPageRoute(builder: (_) => DepartPage(reservation: r)));
    if (ok == true) _recharger();
  }

  /// Lien de paiement Stripe ouvert sur l'appareil de l'agence (le client saisit sa carte).
  Future<void> _payerEnLigne(Reservation r) async {
    final api = SessionScope.api(context);
    TransactionEnLigne? t;
    if (!await executer(context, () async => t = await api.payerEnLigne(r.id, client: false))) return;
    if (!mounted) return;
    await finaliserPaiement(context, t!, client: false);
    _recharger();
  }

  Future<void> _annuler(Reservation r) async {
    if (!await confirmer(context, 'Annuler la réservation ?', '${r.reference} · ${r.client}', ok: 'Annuler')) return;
    if (!mounted) return;
    if (await executer(context, () => SessionScope.api(context).annuler(r.id), succes: 'Réservation annulée.')) {
      _recharger();
    }
  }

  Future<void> _retour(Reservation r) async {
    final ok = await Navigator.push<bool>(context, MaterialPageRoute(builder: (_) => RetourPage(reservation: r)));
    if (ok == true) _recharger();
  }

  Future<void> _paiement(Reservation r) async {
    final ok = await showModalBottomSheet<bool>(
      context: context,
      isScrollControlled: true,
      builder: (_) => _FormulairePaiement(reservation: r),
    );
    if (ok == true) _recharger();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Contrat de location')),
      body: Chargement<Reservation>(
        key: _cle,
        charger: () => SessionScope.api(context).reservation(widget.id),
        construire: (context, r, _) => ListView(
          padding: const EdgeInsets.only(top: 8, bottom: 24),
          children: [
            Section(
              titre: r.reference,
              enfants: [
                Row(
                  children: [
                    Expanded(child: Text(r.client, style: Theme.of(context).textTheme.titleSmall)),
                    PastilleReservation(r.statut, enRetard: r.enRetard),
                  ],
                ),
                const SizedBox(height: 4),
                Text(r.vehicule),
                const SizedBox(height: 8),
                Ligne('Période', periode(r.dateDebut, r.dateFin)),
                if (r.dateDepart != null) Ligne('Départ effectif', dateHeure(r.dateDepart)),
                if (r.kmDepart != null) Ligne('Km au départ', km(r.kmDepart)),
                if (r.dateRetourEffective != null) Ligne('Retour effectif', date(r.dateRetourEffective)),
                if (r.kmRetour != null) Ligne('Km au retour', km(r.kmRetour)),
                if (r.kmParcourus != null) Ligne('Parcourus', km(r.kmParcourus)),
                if (r.etatRetour != null && r.etatRetour!.isNotEmpty) Ligne('État au retour', r.etatRetour!),
                if (r.notes != null && r.notes!.isNotEmpty) Ligne('Notes', r.notes!),
              ],
            ),
            Section(
              titre: 'Facturation',
              enfants: [
                Ligne('Location (${r.jours} j × ${euros(r.tarifJournalier)})', euros(r.montantPrevu)),
                if (r.fraisRetard > 0) Ligne('Retard', euros(r.fraisRetard)),
                if (r.fraisKilometrage > 0) Ligne('Km supplémentaires', euros(r.fraisKilometrage)),
                if (r.fraisDommages > 0) Ligne('Dommages', euros(r.fraisDommages)),
                if (r.fraisCarburant > 0) Ligne('Carburant manquant', euros(r.fraisCarburant)),
                const Divider(),
                Ligne('Total', euros(r.montantTotal), gras: true),
                Ligne('Réglé', euros(r.montantRegle)),
                Ligne('Reste à payer', euros(r.resteAPayer), gras: true),
                if ((r.cautionDetenue ?? 0) > 0) Ligne('Caution encaissée', euros(r.cautionDetenue)),
              ],
            ),
            SectionEtatsDesLieux(reservation: r, client: false, surModification: _recharger),
            SectionCaution(reservation: r, client: false, surModification: _recharger),
            Section(
              titre: 'Paiements',
              enfants: [
                if (r.paiements.isEmpty) const Text('Aucun paiement.'),
                for (final p in r.paiements)
                  Ligne(
                    '${p.type.libelle} · ${p.mode.libelle}\n${dateHeure(p.date)}',
                    '${p.type == TypePaiement.restitutionCaution ? '−' : ''}${euros(p.montant)}',
                  ),
              ],
            ),
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
              child: Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  if (r.statut == StatutReservation.reservee)
                    FilledButton.icon(
                      onPressed: () => _depart(r),
                      icon: const Icon(Icons.key),
                      label: const Text('Départ'),
                    ),
                  if (r.statut == StatutReservation.enCours)
                    FilledButton.icon(
                      onPressed: () => _retour(r),
                      icon: const Icon(Icons.assignment_return),
                      label: const Text('Retour'),
                    ),
                  if (r.statut != StatutReservation.annulee && (r.resteAPayer ?? 0) > 0)
                    OutlinedButton.icon(
                      onPressed: () => _payerEnLigne(r),
                      icon: const Icon(Icons.credit_card),
                      label: const Text('Paiement CB en ligne'),
                    ),
                  if (r.statut != StatutReservation.annulee || (r.cautionDetenue ?? 0) > 0)
                    OutlinedButton.icon(
                      onPressed: () => _paiement(r),
                      icon: const Icon(Icons.payments_outlined),
                      label: const Text('Paiement'),
                    ),
                  if (r.statut == StatutReservation.reservee)
                    TextButton.icon(
                      onPressed: () => _annuler(r),
                      icon: const Icon(Icons.cancel_outlined),
                      label: const Text('Annuler'),
                      style: TextButton.styleFrom(foregroundColor: Theme.of(context).colorScheme.error),
                    ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _FormulairePaiement extends StatefulWidget {
  const _FormulairePaiement({required this.reservation});

  final Reservation reservation;

  @override
  State<_FormulairePaiement> createState() => _FormulairePaiementState();
}

class _FormulairePaiementState extends State<_FormulairePaiement> {
  final _form = GlobalKey<FormState>();
  final _montant = TextEditingController();
  final _commentaire = TextEditingController();
  late TypePaiement _type;
  ModePaiement _mode = ModePaiement.carte;
  bool _envoi = false;

  @override
  void initState() {
    super.initState();
    final r = widget.reservation;
    // Proposition par défaut selon l'avancement du contrat.
    final caution = r.cautionDetenue ?? 0;
    final reste = r.resteAPayer ?? 0;
    _type = switch (r.statut) {
      StatutReservation.reservee => TypePaiement.acompte,
      StatutReservation.enCours when caution == 0 && !r.cautionAutorisee => TypePaiement.caution,
      StatutReservation.enCours => TypePaiement.acompte,
      StatutReservation.terminee when reste > 0 => TypePaiement.solde,
      _ => TypePaiement.restitutionCaution,
    };
    _proposerMontant();
  }

  void _proposerMontant() {
    final r = widget.reservation;
    final v = switch (_type) {
      TypePaiement.solde => r.resteAPayer,
      TypePaiement.caution => r.caution,
      TypePaiement.restitutionCaution => r.cautionDetenue,
      TypePaiement.acompte || TypePaiement.retenueCaution => null,
    };
    _montant.text = v == null || v == 0 ? '' : v.toStringAsFixed(2).replaceAll('.', ',');
  }

  @override
  void dispose() {
    _montant.dispose();
    _commentaire.dispose();
    super.dispose();
  }

  Future<void> _valider() async {
    if (!_form.currentState!.validate()) return;
    setState(() => _envoi = true);
    final navigator = Navigator.of(context);
    final ok = await executer(
      context,
      () => SessionScope.api(context).payer(
        widget.reservation.id,
        montant: double.parse(_montant.text.replaceAll(',', '.')),
        mode: _mode,
        type: _type,
        commentaire: _commentaire.text.trim(),
      ),
      succes: '${_type.libelle} enregistré.',
    );
    if (!mounted) return;
    setState(() => _envoi = false);
    if (ok) navigator.pop(true);
  }

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: EdgeInsets.fromLTRB(20, 20, 20, 20 + MediaQuery.viewInsetsOf(context).bottom),
      child: Form(
        key: _form,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text('Enregistrer un paiement', style: Theme.of(context).textTheme.titleLarge),
            const SizedBox(height: 16),
            DropdownButtonFormField<TypePaiement>(
              initialValue: _type,
              decoration: const InputDecoration(labelText: 'Type'),
              items: [for (final t in TypePaiement.saisissables) DropdownMenuItem(value: t, child: Text(t.libelle))],
              onChanged: (t) => setState(() {
                _type = t!;
                _proposerMontant();
              }),
            ),
            const SizedBox(height: 12),
            DropdownButtonFormField<ModePaiement>(
              initialValue: _mode,
              decoration: const InputDecoration(labelText: 'Mode'),
              items: [for (final m in ModePaiement.values) DropdownMenuItem(value: m, child: Text(m.libelle))],
              onChanged: (m) => setState(() => _mode = m!),
            ),
            const SizedBox(height: 12),
            TextFormField(
              controller: _montant,
              decoration: const InputDecoration(labelText: 'Montant', suffixText: '€'),
              keyboardType: const TextInputType.numberWithOptions(decimal: true),
              inputFormatters: [FilteringTextInputFormatter.allow(RegExp(r'[0-9.,]'))],
              validator: (v) {
                final n = double.tryParse((v ?? '').replaceAll(',', '.'));
                return n == null || n <= 0 ? 'Montant invalide' : null;
              },
            ),
            const SizedBox(height: 12),
            TextFormField(
              controller: _commentaire,
              decoration: const InputDecoration(labelText: 'Commentaire (facultatif)'),
            ),
            const SizedBox(height: 20),
            FilledButton(
              onPressed: _envoi ? null : _valider,
              style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(48)),
              child: Text(_envoi ? 'Enregistrement…' : 'Enregistrer'),
            ),
          ],
        ),
      ),
    );
  }
}
