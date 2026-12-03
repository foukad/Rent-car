import 'package:material_ui/material_ui.dart';

import '../../api/api_exception.dart';
import '../../modeles/modeles.dart';

/// Pastille colorée pour un statut de réservation.
class PastilleReservation extends StatelessWidget {
  const PastilleReservation(this.statut, {super.key, this.enRetard = false});

  final StatutReservation statut;
  final bool enRetard;

  @override
  Widget build(BuildContext context) {
    final (couleur, texte) = enRetard
        ? (Colors.red, 'En retard')
        : switch (statut) {
            StatutReservation.reservee => (Colors.blue, statut.libelle),
            StatutReservation.enCours => (Colors.orange, statut.libelle),
            StatutReservation.terminee => (Colors.green, statut.libelle),
            StatutReservation.annulee => (Colors.grey, statut.libelle),
          };
    return _Pastille(couleur: couleur, texte: texte);
  }
}

class PastilleVehicule extends StatelessWidget {
  const PastilleVehicule(this.statut, {super.key});

  final StatutVehicule statut;

  @override
  Widget build(BuildContext context) {
    final couleur = switch (statut) {
      StatutVehicule.disponible => Colors.green,
      StatutVehicule.loue => Colors.orange,
      StatutVehicule.maintenance => Colors.amber.shade800,
      StatutVehicule.horsService => Colors.grey,
    };
    return _Pastille(couleur: couleur, texte: statut.libelle);
  }
}

class _Pastille extends StatelessWidget {
  const _Pastille({required this.couleur, required this.texte});

  final Color couleur;
  final String texte;

  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
    decoration: BoxDecoration(color: couleur.withValues(alpha: .14), borderRadius: BorderRadius.circular(20)),
    child: Text(
      texte,
      style: TextStyle(color: couleur, fontWeight: FontWeight.w600, fontSize: 12),
    ),
  );
}

IconData iconeVehicule(TypeVehicule t) =>
    t == TypeVehicule.utilitaire ? Icons.local_shipping_outlined : Icons.directions_car_outlined;

/// Charge des données, affiche chargement / erreur / contenu, et se recharge en tirant vers le bas.
class Chargement<T> extends StatefulWidget {
  const Chargement({super.key, required this.charger, required this.construire, this.vide});

  final Future<T> Function() charger;
  final Widget Function(BuildContext context, T donnees, Future<void> Function() recharger) construire;

  /// Message affiché quand la liste chargée est vide.
  final String? vide;

  @override
  State<Chargement<T>> createState() => ChargementState<T>();
}

class ChargementState<T> extends State<Chargement<T>> {
  late Future<T> _future;

  @override
  void initState() {
    super.initState();
    _future = widget.charger();
  }

  Future<void> recharger() async {
    final f = widget.charger();
    setState(() => _future = f);
    try {
      await f;
    } catch (_) {
      // L'erreur est affichée par le FutureBuilder.
    }
  }

  @override
  Widget build(BuildContext context) => FutureBuilder<T>(
    future: _future,
    builder: (context, snap) {
      if (snap.connectionState != ConnectionState.done) {
        return const Center(child: CircularProgressIndicator());
      }
      if (snap.hasError) {
        return _Defilable(
          onRefresh: recharger,
          child: MessageCentre(
            icone: Icons.cloud_off,
            texte: snap.error.toString(),
            action: FilledButton.tonal(onPressed: recharger, child: const Text('Réessayer')),
          ),
        );
      }
      final donnees = snap.data as T;
      if (widget.vide != null && donnees is List && donnees.isEmpty) {
        return _Defilable(
          onRefresh: recharger,
          child: MessageCentre(icone: Icons.inbox_outlined, texte: widget.vide!),
        );
      }
      return RefreshIndicator(onRefresh: recharger, child: widget.construire(context, donnees, recharger));
    },
  );
}

class _Defilable extends StatelessWidget {
  const _Defilable({required this.onRefresh, required this.child});

  final Future<void> Function() onRefresh;
  final Widget child;

  @override
  Widget build(BuildContext context) => RefreshIndicator(
    onRefresh: onRefresh,
    child: LayoutBuilder(
      builder: (context, c) => SingleChildScrollView(
        physics: const AlwaysScrollableScrollPhysics(),
        child: SizedBox(height: c.maxHeight, child: child),
      ),
    ),
  );
}

class MessageCentre extends StatelessWidget {
  const MessageCentre({super.key, required this.icone, required this.texte, this.action});

  final IconData icone;
  final String texte;
  final Widget? action;

  @override
  Widget build(BuildContext context) => Center(
    child: Padding(
      padding: const EdgeInsets.all(32),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(icone, size: 48, color: Theme.of(context).colorScheme.outline),
          const SizedBox(height: 12),
          Text(texte, textAlign: TextAlign.center),
          if (action != null) ...[const SizedBox(height: 16), action!],
        ],
      ),
    ),
  );
}

/// Ligne « libellé : valeur » pour les fiches.
class Ligne extends StatelessWidget {
  const Ligne(this.libelle, this.valeur, {super.key, this.gras = false});

  final String libelle;
  final String valeur;
  final bool gras;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.symmetric(vertical: 4),
    child: Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Expanded(
          child: Text(libelle, style: TextStyle(color: Theme.of(context).colorScheme.onSurfaceVariant)),
        ),
        const SizedBox(width: 12),
        Flexible(
          child: Text(
            valeur,
            textAlign: TextAlign.right,
            style: TextStyle(fontWeight: gras ? FontWeight.bold : FontWeight.w500),
          ),
        ),
      ],
    ),
  );
}

class Section extends StatelessWidget {
  const Section({super.key, required this.titre, required this.enfants});

  final String titre;
  final List<Widget> enfants;

  @override
  Widget build(BuildContext context) => Card(
    margin: const EdgeInsets.fromLTRB(16, 8, 16, 8),
    child: Padding(
      padding: const EdgeInsets.all(16),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(titre, style: Theme.of(context).textTheme.titleMedium),
          const SizedBox(height: 8),
          ...enfants,
        ],
      ),
    ),
  );
}

/// Exécute une action serveur en affichant le résultat ou l'erreur dans un SnackBar.
Future<bool> executer(BuildContext context, Future<void> Function() action, {String? succes}) async {
  final messenger = ScaffoldMessenger.of(context);
  try {
    await action();
    if (succes != null) messenger.showSnackBar(SnackBar(content: Text(succes)));
    return true;
  } on ApiException catch (e) {
    messenger.showSnackBar(SnackBar(content: Text(e.toString()), backgroundColor: Colors.red.shade700));
    return false;
  }
}

Future<bool> confirmer(BuildContext context, String titre, String message, {String ok = 'Confirmer'}) async =>
    await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(titre),
        content: Text(message),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Retour')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: Text(ok)),
        ],
      ),
    ) ??
    false;

/// Bouton de déconnexion pour les AppBar.
class BoutonDeconnexion extends StatelessWidget {
  const BoutonDeconnexion({super.key, required this.onDeconnexion});

  final VoidCallback onDeconnexion;

  @override
  Widget build(BuildContext context) => IconButton(
    tooltip: 'Se déconnecter',
    icon: const Icon(Icons.logout),
    onPressed: () async {
      if (await confirmer(context, 'Déconnexion', 'Voulez-vous vous déconnecter ?', ok: 'Se déconnecter')) {
        onDeconnexion();
      }
    },
  );
}
