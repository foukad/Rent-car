import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../../api/session_controller.dart';
import '../../modeles/modeles.dart';
import '../commun/etat_des_lieux.dart';
import '../commun/format.dart';
import '../commun/widgets.dart';

/// Saisie du retour : le serveur calcule retard, kilomètres supplémentaires et total.
class RetourPage extends StatefulWidget {
  const RetourPage({super.key, required this.reservation});

  final Reservation reservation;

  @override
  State<RetourPage> createState() => _RetourPageState();
}

class _RetourPageState extends State<RetourPage> {
  final _form = GlobalKey<FormState>();
  final _km = TextEditingController();
  final _fraisDommages = TextEditingController(text: '0');
  final _etat = TextEditingController();
  DateTime _date = Calendrier.aujourdhui();
  bool _maintenance = false;
  bool _envoi = false;
  // État des lieux de retour, pré-rempli avec celui du départ (dommages existants = non nouveaux).
  late int _carburant = widget.reservation.etatDesLieux(MomentEdl.depart)?.carburant ?? 8;
  late Proprete? _proprete = Proprete.propre;
  late List<Dommage> _dommages = [
    for (final d in widget.reservation.etatDesLieux(MomentEdl.depart)?.dommages ?? const <Dommage>[])
      d.copie(nouveau: false),
  ];

  @override
  void dispose() {
    _km.dispose();
    _fraisDommages.dispose();
    _etat.dispose();
    super.dispose();
  }

  Future<void> _valider() async {
    if (!_form.currentState!.validate()) return;
    setState(() => _envoi = true);
    final navigator = Navigator.of(context);
    final r = widget.reservation;
    Reservation? cloturee;
    final ok = await executer(context, () async {
      cloturee = await SessionScope.api(context).retour(
        r.id,
        kmRetour: int.parse(_km.text),
        dateRetour: _date,
        fraisDommages: double.tryParse(_fraisDommages.text.replaceAll(',', '.')) ?? 0,
        etatRetour: _etat.text.trim(),
        mettreEnMaintenance: _maintenance,
        carburant: _carburant,
        proprete: _proprete,
        dommages: _dommages,
      );
    });
    if (!mounted) return;
    setState(() => _envoi = false);
    if (!ok) return;
    final c = cloturee!;
    await showDialog<void>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Location clôturée'),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Ligne('Kilomètres parcourus', km(c.kmParcourus)),
            if (c.fraisRetard > 0) Ligne('Retard', euros(c.fraisRetard)),
            if (c.fraisKilometrage > 0) Ligne('Km supplémentaires', euros(c.fraisKilometrage)),
            if (c.fraisDommages > 0) Ligne('Dommages', euros(c.fraisDommages)),
            if (c.fraisCarburant > 0) Ligne('Carburant manquant', euros(c.fraisCarburant)),
            Ligne('Total', euros(c.montantTotal), gras: true),
            Ligne('Reste à payer', euros(c.resteAPayer), gras: true),
            if (c.cautionAutorisee) ...[
              Ligne('Empreinte de caution', euros(c.cautionPreautorisee)),
              Ligne('Retenue proposée', euros(c.retenueCautionProposee), gras: true),
              const SizedBox(height: 8),
              const Text('Régularisez la caution depuis le contrat (retenue ou libération).'),
            ] else if ((c.cautionDetenue ?? 0) > 0)
              Ligne('Caution à restituer', euros(c.cautionDetenue)),
          ],
        ),
        actions: [FilledButton(onPressed: () => Navigator.pop(context), child: const Text('OK'))],
      ),
    );
    navigator.pop(true);
  }

  @override
  Widget build(BuildContext context) {
    final r = widget.reservation;
    return Scaffold(
      appBar: AppBar(title: Text('Retour · ${r.reference}')),
      body: Form(
        key: _form,
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            Text(r.vehicule, style: Theme.of(context).textTheme.titleMedium),
            Text('${r.client} · retour prévu le ${date(r.dateFin)} · départ à ${km(r.kmDepart)}'),
            const SizedBox(height: 20),
            TextFormField(
              controller: _km,
              decoration: const InputDecoration(labelText: 'Kilométrage au retour', suffixText: 'km'),
              keyboardType: TextInputType.number,
              inputFormatters: [FilteringTextInputFormatter.digitsOnly],
              validator: (v) {
                final n = int.tryParse(v ?? '');
                if (n == null) return 'Obligatoire';
                if (r.kmDepart != null && n < r.kmDepart!) return 'Inférieur au km de départ (${r.kmDepart})';
                return null;
              },
            ),
            const SizedBox(height: 14),
            InkWell(
              onTap: () async {
                final d = await showDatePicker(
                  context: context,
                  initialDate: _date,
                  firstDate: r.dateDebut,
                  lastDate: Calendrier.aujourdhui(),
                );
                if (d != null) setState(() => _date = d);
              },
              child: InputDecorator(
                decoration: const InputDecoration(labelText: 'Date de retour', suffixIcon: Icon(Icons.calendar_today)),
                child: Text(date(_date)),
              ),
            ),
            const SizedBox(height: 16),
            Text('État des lieux de retour', style: Theme.of(context).textTheme.titleSmall),
            const SizedBox(height: 8),
            SaisieEdlChamps(
              auRetour: true,
              carburant: _carburant,
              proprete: _proprete,
              dommages: _dommages,
              surCarburant: (v) => setState(() => _carburant = v),
              surProprete: (v) => setState(() => _proprete = v),
              surDommages: (v) => setState(() => _dommages = v),
            ),
            if (_dommages.any((d) => d.nouveau))
              Padding(
                padding: const EdgeInsets.only(top: 4),
                child: Text(
                  'Nouveaux dommages : indiquez leur coût ci-dessous (il pourra être retenu sur la caution).',
                  style: TextStyle(color: Theme.of(context).colorScheme.error),
                ),
              ),
            const SizedBox(height: 14),
            TextFormField(
              controller: _fraisDommages,
              decoration: const InputDecoration(labelText: 'Frais de dommages', suffixText: '€'),
              keyboardType: const TextInputType.numberWithOptions(decimal: true),
              inputFormatters: [FilteringTextInputFormatter.allow(RegExp(r'[0-9.,]'))],
            ),
            const SizedBox(height: 14),
            TextFormField(
              controller: _etat,
              maxLines: 3,
              maxLength: 1000,
              decoration: const InputDecoration(labelText: 'Observations'),
            ),
            SwitchListTile(
              contentPadding: EdgeInsets.zero,
              title: const Text('Envoyer en maintenance'),
              subtitle: const Text('Le véhicule ne sera plus réservable jusqu\'à sa remise en service.'),
              value: _maintenance,
              onChanged: (v) => setState(() => _maintenance = v),
            ),
            const SizedBox(height: 16),
            FilledButton(
              onPressed: _envoi ? null : _valider,
              style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(50)),
              child: Text(_envoi ? 'Clôture…' : 'Clôturer la location'),
            ),
          ],
        ),
      ),
    );
  }
}
