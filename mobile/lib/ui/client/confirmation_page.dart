import 'package:material_ui/material_ui.dart';

import '../../api/session_controller.dart';
import '../../modeles/modeles.dart';
import '../commun/format.dart';
import '../commun/widgets.dart';

/// Récapitulatif avant de réserver. Renvoie `true` si la réservation a été créée.
class ConfirmationPage extends StatefulWidget {
  const ConfirmationPage({super.key, required this.vehicule, required this.periode});

  final Vehicule vehicule;
  final DateTimeRange periode;

  @override
  State<ConfirmationPage> createState() => _ConfirmationPageState();
}

class _ConfirmationPageState extends State<ConfirmationPage> {
  final _notes = TextEditingController();
  bool _envoi = false;

  @override
  void dispose() {
    _notes.dispose();
    super.dispose();
  }

  Future<void> _reserver() async {
    setState(() => _envoi = true);
    final navigator = Navigator.of(context);
    Reservation? r;
    final ok = await executer(context, () async {
      r = await SessionScope.api(context)
          .reserver(widget.vehicule.id, widget.periode.start, widget.periode.end, notes: _notes.text.trim());
    });
    if (!mounted) return;
    setState(() => _envoi = false);
    if (!ok) return;
    await showDialog<void>(
      context: context,
      builder: (context) => AlertDialog(
        icon: const Icon(Icons.check_circle, color: Colors.green, size: 48),
        title: const Text('Réservation confirmée'),
        content: Text(
          'Référence ${r!.reference}\n\n'
          'Présentez-vous à l\'agence le ${date(r!.dateDebut)} avec votre permis. '
          'La caution de ${euros(r!.caution)} sera demandée au départ.',
        ),
        actions: [FilledButton(onPressed: () => Navigator.pop(context), child: const Text('OK'))],
      ),
    );
    navigator.pop(true);
  }

  @override
  Widget build(BuildContext context) {
    final v = widget.vehicule;
    final p = widget.periode;
    final jours = joursFactures(p.start, p.end);
    return Scaffold(
      appBar: AppBar(title: const Text('Confirmer la réservation')),
      body: ListView(
        padding: const EdgeInsets.symmetric(vertical: 8),
        children: [
          Section(
            titre: v.libelle,
            enfants: [
              Ligne('Type', v.type.libelle),
              Ligne('Carburant', v.carburant),
              if (v.places != null) Ligne('Places', '${v.places}'),
              if (v.volumeM3 != null)
                Ligne('Volume utile', '${v.volumeM3!.toStringAsFixed(1).replaceAll('.', ',')} m³'),
            ],
          ),
          Section(
            titre: 'Période',
            enfants: [Ligne('Départ', date(p.start)), Ligne('Retour', date(p.end)), Ligne('Jours facturés', '$jours')],
          ),
          Section(
            titre: 'Tarif',
            enfants: [
              Ligne('Prix par jour', euros(v.tarifJournalier)),
              Ligne('Montant estimé', euros(v.tarifJournalier * jours), gras: true),
              Ligne('Caution (au départ)', euros(v.caution)),
              const SizedBox(height: 8),
              Text(
                '200 km inclus par jour, kilomètres supplémentaires et retards facturés au retour.',
                style: Theme.of(context).textTheme.bodySmall,
              ),
            ],
          ),
          Padding(
            padding: const EdgeInsets.all(16),
            child: TextField(
              controller: _notes,
              maxLength: 1000,
              maxLines: 3,
              decoration: const InputDecoration(labelText: 'Remarque pour l\'agence (facultatif)'),
            ),
          ),
        ],
      ),
      bottomNavigationBar: SafeArea(
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: FilledButton(
            onPressed: _envoi ? null : _reserver,
            style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(50)),
            child: Text(_envoi ? 'Réservation…' : 'Réserver pour ${euros(v.tarifJournalier * jours)}'),
          ),
        ),
      ),
    );
  }
}
