import 'package:material_ui/material_ui.dart';

import '../../api/session_controller.dart';
import '../../modeles/modeles.dart';
import '../commun/format.dart';
import '../commun/widgets.dart';

class FlottePage extends StatefulWidget {
  const FlottePage({super.key});

  @override
  State<FlottePage> createState() => _FlottePageState();
}

class _FlottePageState extends State<FlottePage> {
  StatutVehicule? _filtre;

  Future<void> _changerStatut(Vehicule v, Future<void> Function() recharger) async {
    if (v.statut == StatutVehicule.loue) {
      ScaffoldMessenger.of(context)
          .showSnackBar(const SnackBar(content: Text('Véhicule loué : son statut change au retour de la location.')));
      return;
    }
    final choix = await showModalBottomSheet<StatutVehicule>(
      context: context,
      builder: (context) => SafeArea(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            ListTile(title: Text(v.libelle), subtitle: Text('${v.immatriculation} · ${km(v.kilometrage)}')),
            const Divider(height: 1),
            for (final s in [StatutVehicule.disponible, StatutVehicule.maintenance, StatutVehicule.horsService])
              ListTile(
                leading: Icon(s == v.statut ? Icons.radio_button_checked : Icons.radio_button_unchecked),
                title: Text(s.libelle),
                onTap: () => Navigator.pop(context, s),
              ),
          ],
        ),
      ),
    );
    if (choix == null || choix == v.statut || !mounted) return;
    final ok = await executer(
      context,
      () => SessionScope.api(context).changerStatut(v, choix),
      succes: '${v.libelle} : ${choix.libelle.toLowerCase()}',
    );
    if (ok) recharger();
  }

  @override
  Widget build(BuildContext context) {
    final api = SessionScope.api(context);
    return Scaffold(
      appBar: AppBar(
        title: const Text('Flotte'),
        bottom: PreferredSize(
          preferredSize: const Size.fromHeight(56),
          child: SizedBox(
            height: 56,
            child: ListView(
              scrollDirection: Axis.horizontal,
              padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
              children: [
                for (final s in [null, ...StatutVehicule.values])
                  Padding(
                    padding: const EdgeInsets.only(right: 8),
                    child: ChoiceChip(
                      label: Text(s?.libelle ?? 'Tous'),
                      selected: _filtre == s,
                      onSelected: (_) => setState(() => _filtre = s),
                    ),
                  ),
              ],
            ),
          ),
        ),
      ),
      body: Chargement<List<Vehicule>>(
        charger: api.flotte,
        vide: 'Aucun véhicule.',
        construire: (context, liste, recharger) {
          final filtres = _filtre == null ? liste : liste.where((v) => v.statut == _filtre).toList();
          return ListView.separated(
            physics: const AlwaysScrollableScrollPhysics(),
            itemCount: filtres.length,
            separatorBuilder: (_, _) => const Divider(height: 1),
            itemBuilder: (context, i) {
              final v = filtres[i];
              return ListTile(
                leading: Icon(iconeVehicule(v.type)),
                title: Text(v.libelle),
                subtitle: Text('${v.immatriculation} · ${km(v.kilometrage)} · ${euros(v.tarifJournalier)}/j'),
                trailing: PastilleVehicule(v.statut),
                onTap: () => _changerStatut(v, recharger),
              );
            },
          );
        },
      ),
    );
  }
}
