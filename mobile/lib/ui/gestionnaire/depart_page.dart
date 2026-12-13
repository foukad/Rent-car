import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../../api/session_controller.dart';
import '../../modeles/modeles.dart';
import '../commun/etat_des_lieux.dart';
import '../commun/format.dart';
import '../commun/widgets.dart';

/// Remise des clés : état des lieux de départ (compteur, carburant, propreté, dommages).
/// Le PV signé et les photos s'ajoutent ensuite depuis le contrat.
class DepartPage extends StatefulWidget {
  const DepartPage({super.key, required this.reservation});

  final Reservation reservation;

  @override
  State<DepartPage> createState() => _DepartPageState();
}

class _DepartPageState extends State<DepartPage> {
  final _form = GlobalKey<FormState>();
  final _km = TextEditingController();
  final _observations = TextEditingController();
  int _carburant = 8;
  Proprete? _proprete = Proprete.propre;
  List<Dommage> _dommages = [];
  int? _kmConnu;
  bool _vehiculeCharge = false;
  bool _envoi = false;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (!_vehiculeCharge) {
      _vehiculeCharge = true;
      _chargerVehicule();
    }
  }

  Future<void> _chargerVehicule() async {
    final api = SessionScope.api(context);
    try {
      // Depuis le tableau de bord, la réservation est un résumé sans l'identifiant du véhicule.
      final vehiculeId = widget.reservation.vehiculeId ?? (await api.reservation(widget.reservation.id)).vehiculeId!;
      final v = await api.vehicule(vehiculeId);
      if (!mounted) return;
      setState(() {
        _kmConnu = v.kilometrage;
        if (_km.text.isEmpty) _km.text = '${v.kilometrage}';
      });
    } catch (_) {
      // Pré-remplissage seulement : la saisie reste possible.
    }
  }

  @override
  void dispose() {
    _km.dispose();
    _observations.dispose();
    super.dispose();
  }

  Future<void> _valider() async {
    if (!_form.currentState!.validate()) return;
    setState(() => _envoi = true);
    final navigator = Navigator.of(context);
    final ok = await executer(
      context,
      () => SessionScope.api(context).depart(
        widget.reservation.id,
        SaisieEdl(
          kilometrage: int.parse(_km.text),
          carburant: _carburant,
          proprete: _proprete,
          dommages: _dommages,
          observations: _observations.text.trim(),
        ),
      ),
      succes: 'Départ enregistré. Déposez le PV signé depuis le contrat.',
    );
    if (!mounted) return;
    setState(() => _envoi = false);
    if (ok) navigator.pop(true);
  }

  @override
  Widget build(BuildContext context) {
    final r = widget.reservation;
    return Scaffold(
      appBar: AppBar(title: Text('Départ · ${r.reference}')),
      body: Form(
        key: _form,
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            Text(r.vehicule, style: Theme.of(context).textTheme.titleMedium),
            Text('${r.client} · ${periode(r.dateDebut, r.dateFin)}'),
            const SizedBox(height: 20),
            TextFormField(
              controller: _km,
              decoration: InputDecoration(
                labelText: 'Kilométrage au compteur',
                suffixText: 'km',
                helperText: _kmConnu == null ? null : 'Dernier relevé : ${km(_kmConnu)}',
              ),
              keyboardType: TextInputType.number,
              inputFormatters: [FilteringTextInputFormatter.digitsOnly],
              validator: (v) {
                final n = int.tryParse(v ?? '');
                if (n == null) return 'Obligatoire';
                if (_kmConnu != null && n < _kmConnu!) return 'Inférieur au dernier relevé ($_kmConnu)';
                return null;
              },
            ),
            const SizedBox(height: 16),
            SaisieEdlChamps(
              carburant: _carburant,
              proprete: _proprete,
              dommages: _dommages,
              surCarburant: (v) => setState(() => _carburant = v),
              surProprete: (v) => setState(() => _proprete = v),
              surDommages: (v) => setState(() => _dommages = v),
            ),
            const SizedBox(height: 12),
            TextFormField(
              controller: _observations,
              maxLines: 2,
              maxLength: 1000,
              decoration: const InputDecoration(labelText: 'Observations'),
            ),
            const SizedBox(height: 8),
            FilledButton.icon(
              onPressed: _envoi ? null : _valider,
              icon: const Icon(Icons.key),
              style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(50)),
              label: Text(_envoi ? 'Enregistrement…' : 'Valider l\'état des lieux et remettre les clés'),
            ),
          ],
        ),
      ),
    );
  }
}
