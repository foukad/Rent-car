import 'package:material_ui/material_ui.dart';

import '../../api/session_controller.dart';
import '../../modeles/modeles.dart';
import '../commun/format.dart';
import '../commun/widgets.dart';

class ProfilPage extends StatelessWidget {
  const ProfilPage({super.key});

  @override
  Widget build(BuildContext context) {
    final session = SessionScope.of(context);
    return Scaffold(
      appBar: AppBar(
        title: const Text('Mon profil'),
        actions: [BoutonDeconnexion(onDeconnexion: session.deconnecter)],
      ),
      body: Chargement<ProfilClient>(
        charger: session.api.monProfil,
        construire: (context, p, _) => ListView(
          padding: const EdgeInsets.symmetric(vertical: 8),
          children: [
            Section(
              titre: '${p.prenom} ${p.nom}',
              enfants: [
                Ligne('E-mail', p.email),
                Ligne('Téléphone', p.telephone),
                if (p.adresse != null && p.adresse!.isNotEmpty) Ligne('Adresse', p.adresse!),
              ],
            ),
            Section(
              titre: 'Permis de conduire',
              enfants: [Ligne('Numéro', p.numeroPermis), Ligne('Obtenu le', date(p.datePermis))],
            ),
            const Padding(
              padding: EdgeInsets.all(16),
              child: Text('Pour modifier ces informations, adressez-vous à l\'agence.'),
            ),
          ],
        ),
      ),
    );
  }
}
