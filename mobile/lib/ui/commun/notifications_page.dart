import 'package:material_ui/material_ui.dart';

import '../../api/session_controller.dart';
import '../../modeles/modeles.dart';
import 'format.dart';
import 'widgets.dart';

/// Notifications in-app du client (ses réservations) ou de l'agence (gestionnaire).
class NotificationsPage extends StatefulWidget {
  const NotificationsPage({super.key, required this.client, this.ouvrirReservation});

  final bool client;
  final void Function(BuildContext context, int reservationId)? ouvrirReservation;

  @override
  State<NotificationsPage> createState() => _NotificationsPageState();
}

class _NotificationsPageState extends State<NotificationsPage> {
  final _cle = GlobalKey<ChargementState<List<NotificationApp>>>();

  Future<void> _toutLire() async {
    if (await executer(context, () => SessionScope.api(context).toutMarquerLu(client: widget.client))) {
      _cle.currentState?.recharger();
    }
  }

  Future<void> _ouvrir(NotificationApp n) async {
    final api = SessionScope.api(context);
    if (!n.lue) {
      await api.marquerNotificationLue(n.id, client: widget.client);
      _cle.currentState?.recharger();
    }
    if (!mounted) return;
    if (n.reservationId != null) widget.ouvrirReservation?.call(context, n.reservationId!);
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(
      title: const Text('Notifications'),
      actions: [IconButton(tooltip: 'Tout marquer comme lu', icon: const Icon(Icons.done_all), onPressed: _toutLire)],
    ),
    body: Chargement<List<NotificationApp>>(
      key: _cle,
      charger: () => SessionScope.api(context).notifications(client: widget.client),
      vide: 'Aucune notification pour le moment.',
      construire: (context, liste, _) => ListView.separated(
        itemCount: liste.length,
        separatorBuilder: (_, _) => const Divider(height: 1),
        itemBuilder: (context, i) {
          final n = liste[i];
          return ListTile(
            leading: Icon(
              n.lue ? Icons.notifications_none : Icons.notifications_active,
              color: n.lue ? null : Theme.of(context).colorScheme.primary,
            ),
            title: Text(n.titre, style: TextStyle(fontWeight: n.lue ? FontWeight.normal : FontWeight.bold)),
            subtitle: Text('${n.message}\n${dateHeure(n.creeLe)}'),
            isThreeLine: true,
            onTap: () => _ouvrir(n),
          );
        },
      ),
    ),
  );
}

/// Icône cloche avec le nombre de notifications non lues, rafraîchi à chaque affichage.
class BoutonNotifications extends StatefulWidget {
  const BoutonNotifications({super.key, required this.client, this.ouvrirReservation});

  final bool client;
  final void Function(BuildContext context, int reservationId)? ouvrirReservation;

  @override
  State<BoutonNotifications> createState() => _BoutonNotificationsState();
}

class _BoutonNotificationsState extends State<BoutonNotifications> {
  int _nonLues = 0;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    _compter();
  }

  Future<void> _compter() async {
    try {
      final n = await SessionScope.api(context).notificationsNonLues(client: widget.client);
      if (mounted) setState(() => _nonLues = n);
    } catch (_) {
      // Compteur indicatif : une erreur réseau ne doit pas gêner l'écran.
    }
  }

  @override
  Widget build(BuildContext context) => IconButton(
    tooltip: 'Notifications',
    icon: Badge(
      isLabelVisible: _nonLues > 0,
      label: Text('$_nonLues'),
      child: const Icon(Icons.notifications_outlined),
    ),
    onPressed: () async {
      await Navigator.push(
        context,
        MaterialPageRoute(
          builder: (_) => NotificationsPage(client: widget.client, ouvrirReservation: widget.ouvrirReservation),
        ),
      );
      _compter();
    },
  );
}
