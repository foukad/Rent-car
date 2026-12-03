import 'package:material_ui/material_ui.dart';

import '../../api/session_controller.dart';
import '../../modeles/modeles.dart';
import '../commun/format.dart';
import '../commun/widgets.dart';
import 'confirmation_page.dart';

/// Recherche des véhicules libres sur une période.
class RecherchePage extends StatefulWidget {
  const RecherchePage({super.key, required this.surReservation});

  final VoidCallback surReservation;

  @override
  State<RecherchePage> createState() => _RecherchePageState();
}

class _RecherchePageState extends State<RecherchePage> {
  late DateTimeRange _periode;
  TypeVehicule? _type;
  Future<List<Vehicule>>? _resultats;

  @override
  void initState() {
    super.initState();
    final demain = Calendrier.aujourdhui().add(const Duration(days: 1));
    _periode = DateTimeRange(start: demain, end: demain.add(const Duration(days: 2)));
  }

  Future<void> _choisirPeriode() async {
    final p = await showDateRangePicker(
      context: context,
      firstDate: Calendrier.aujourdhui(),
      lastDate: Calendrier.aujourdhui().add(const Duration(days: 365)),
      initialDateRange: _periode,
      helpText: 'Période de location',
      saveText: 'Valider',
    );
    if (p != null) {
      setState(() => _periode = p);
      _rechercher();
    }
  }

  void _rechercher() {
    setState(() {
      _resultats = SessionScope.api(context).vehiculesDisponibles(_periode.start, _periode.end, type: _type);
    });
  }

  @override
  Widget build(BuildContext context) {
    final jours = joursFactures(_periode.start, _periode.end);
    return Scaffold(
      appBar: AppBar(title: const Text('Louer un véhicule')),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
            child: Column(
              children: [
                InkWell(
                  onTap: _choisirPeriode,
                  borderRadius: BorderRadius.circular(4),
                  child: InputDecorator(
                    decoration: const InputDecoration(labelText: 'Période', prefixIcon: Icon(Icons.date_range)),
                    child: Text(
                      '${dateCourte(_periode.start)} → ${dateCourte(_periode.end)}  ·  $jours jour${jours > 1 ? 's' : ''}',
                    ),
                  ),
                ),
                const SizedBox(height: 12),
                SizedBox(
                  width: double.infinity,
                  child: SegmentedButton<TypeVehicule?>(
                    segments: const [
                      ButtonSegment(value: null, label: Text('Tous')),
                      ButtonSegment(
                        value: TypeVehicule.voiture,
                        label: Text('Voitures'),
                        icon: Icon(Icons.directions_car_outlined),
                      ),
                      ButtonSegment(
                        value: TypeVehicule.utilitaire,
                        label: Text('Utilitaires'),
                        icon: Icon(Icons.local_shipping_outlined),
                      ),
                    ],
                    selected: {_type},
                    onSelectionChanged: (s) {
                      setState(() => _type = s.first);
                      _rechercher();
                    },
                  ),
                ),
                const SizedBox(height: 12),
                FilledButton.icon(
                  onPressed: _rechercher,
                  icon: const Icon(Icons.search),
                  label: const Text('Voir les véhicules disponibles'),
                  style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(44)),
                ),
              ],
            ),
          ),
          const Divider(height: 1),
          Expanded(
            child: _resultats == null
                ? const MessageCentre(
                    icone: Icons.event_available,
                    texte: 'Choisissez vos dates pour voir les véhicules libres.',
                  )
                : FutureBuilder<List<Vehicule>>(
                    future: _resultats,
                    builder: (context, snap) {
                      if (snap.connectionState != ConnectionState.done) {
                        return const Center(child: CircularProgressIndicator());
                      }
                      if (snap.hasError) return MessageCentre(icone: Icons.cloud_off, texte: snap.error.toString());
                      final liste = snap.data!;
                      if (liste.isEmpty) {
                        return const MessageCentre(
                          icone: Icons.car_crash_outlined,
                          texte: 'Aucun véhicule libre sur cette période.',
                        );
                      }
                      return ListView.builder(
                        padding: const EdgeInsets.symmetric(vertical: 8),
                        itemCount: liste.length,
                        itemBuilder: (context, i) => _CarteVehicule(
                          vehicule: liste[i],
                          jours: jours,
                          onTap: () async {
                            final ok = await Navigator.push<bool>(
                              context,
                              MaterialPageRoute(
                                builder: (_) => ConfirmationPage(vehicule: liste[i], periode: _periode),
                              ),
                            );
                            if (ok == true) {
                              _rechercher();
                              widget.surReservation();
                            }
                          },
                        ),
                      );
                    },
                  ),
          ),
        ],
      ),
    );
  }
}

class _CarteVehicule extends StatelessWidget {
  const _CarteVehicule({required this.vehicule, required this.jours, required this.onTap});

  final Vehicule vehicule;
  final int jours;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final v = vehicule;
    final theme = Theme.of(context);
    final details = [
      v.carburant,
      if (v.places != null) '${v.places} places',
      if (v.volumeM3 != null) '${v.volumeM3!.toStringAsFixed(1).replaceAll('.', ',')} m³',
    ].join(' · ');
    return Card(
      margin: const EdgeInsets.symmetric(horizontal: 16, vertical: 6),
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(12),
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: Row(
            children: [
              CircleAvatar(
                radius: 26,
                backgroundColor: theme.colorScheme.primaryContainer,
                child: Icon(iconeVehicule(v.type), color: theme.colorScheme.onPrimaryContainer),
              ),
              const SizedBox(width: 16),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(v.libelle, style: theme.textTheme.titleMedium),
                    Text(details, style: TextStyle(color: theme.colorScheme.onSurfaceVariant)),
                    const SizedBox(height: 4),
                    Text('${euros(v.tarifJournalier)} / jour', style: theme.textTheme.bodySmall),
                  ],
                ),
              ),
              Column(
                crossAxisAlignment: CrossAxisAlignment.end,
                children: [
                  Text(
                    euros(v.tarifJournalier * jours),
                    style: theme.textTheme.titleMedium?.copyWith(
                      color: theme.colorScheme.primary,
                      fontWeight: FontWeight.bold,
                    ),
                  ),
                  Text('total', style: theme.textTheme.bodySmall),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}
