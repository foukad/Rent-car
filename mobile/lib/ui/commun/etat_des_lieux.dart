import 'package:file_picker/file_picker.dart';
import 'package:image_picker/image_picker.dart';
import 'package:material_ui/material_ui.dart';
import 'package:url_launcher/url_launcher.dart';

import '../../api/session_controller.dart';
import '../../modeles/modeles.dart';
import 'format.dart';
import 'widgets.dart';

/// Zones proposées lors de l'ajout d'un dommage (saisie libre possible).
const zonesVehicule = [
  'Pare-chocs avant',
  'Pare-chocs arrière',
  'Capot',
  'Pare-brise',
  'Toit',
  'Hayon / coffre',
  'Aile avant gauche',
  'Aile avant droite',
  'Portière avant gauche',
  'Portière avant droite',
  'Portière arrière gauche',
  'Portière arrière droite',
  'Rétroviseur',
  'Jante / pneu',
  'Intérieur / sièges',
];

/// Jauge de carburant (ou de charge) en huitièmes.
class JaugeCarburant extends StatelessWidget {
  const JaugeCarburant(this.huitiemes, {super.key});

  final int huitiemes;

  @override
  Widget build(BuildContext context) => Row(
    mainAxisSize: MainAxisSize.min,
    children: [
      const Icon(Icons.local_gas_station, size: 18),
      const SizedBox(width: 6),
      SizedBox(
        width: 80,
        child: LinearProgressIndicator(value: huitiemes / 8, minHeight: 8, borderRadius: BorderRadius.circular(4)),
      ),
      const SizedBox(width: 8),
      Text(libelleCarburant(huitiemes)),
    ],
  );
}

String libelleCarburant(int h) => switch (h) {
  8 => 'Plein',
  0 => 'Vide',
  4 => '1/2',
  2 => '1/4',
  6 => '3/4',
  _ => '$h/8',
};

/// Saisie commune au départ et au retour : jauge, propreté et liste des dommages.
class SaisieEdlChamps extends StatelessWidget {
  const SaisieEdlChamps({
    super.key,
    required this.carburant,
    required this.proprete,
    required this.dommages,
    required this.surCarburant,
    required this.surProprete,
    required this.surDommages,
    this.auRetour = false,
  });

  final int carburant;
  final Proprete? proprete;
  final List<Dommage> dommages;
  final bool auRetour;
  final ValueChanged<int> surCarburant;
  final ValueChanged<Proprete?> surProprete;
  final ValueChanged<List<Dommage>> surDommages;

  Future<void> _ajouterDommage(BuildContext context) async {
    final d = await showDialog<Dommage>(
      context: context,
      builder: (_) => _DialogueDommage(auRetour: auRetour),
    );
    if (d != null) surDommages([...dommages, d]);
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text('Carburant / charge : ${libelleCarburant(carburant)}', style: theme.textTheme.labelLarge),
        Slider(
          value: carburant.toDouble(),
          max: 8,
          divisions: 8,
          label: libelleCarburant(carburant),
          onChanged: (v) => surCarburant(v.round()),
        ),
        Text('Propreté', style: theme.textTheme.labelLarge),
        const SizedBox(height: 6),
        SegmentedButton<Proprete>(
          segments: [for (final p in Proprete.values) ButtonSegment(value: p, label: Text(p.libelle))],
          selected: {?proprete},
          emptySelectionAllowed: true,
          onSelectionChanged: (s) => surProprete(s.isEmpty ? null : s.first),
        ),
        const SizedBox(height: 16),
        Row(
          children: [
            Expanded(child: Text('Dommages (${dommages.length})', style: theme.textTheme.labelLarge)),
            TextButton.icon(
              onPressed: () => _ajouterDommage(context),
              icon: const Icon(Icons.add),
              label: const Text('Ajouter'),
            ),
          ],
        ),
        if (dommages.isEmpty) const Text('Aucun dommage relevé.'),
        for (final (i, d) in dommages.indexed)
          ListTile(
            contentPadding: EdgeInsets.zero,
            dense: true,
            leading: Icon(Icons.car_crash_outlined, color: d.nouveau ? theme.colorScheme.error : null),
            title: Text(d.libelle),
            subtitle: Text(
              d.gravite.libelle + (auRetour ? (d.nouveau ? ' · nouveau' : ' · déjà présent au départ') : ''),
            ),
            trailing: Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                if (auRetour)
                  Tooltip(
                    message: 'Nouveau dommage (imputable à la location)',
                    child: Switch(
                      value: d.nouveau,
                      onChanged: (v) => surDommages([...dommages]..[i] = d.copie(nouveau: v)),
                    ),
                  ),
                IconButton(
                  tooltip: 'Retirer',
                  icon: const Icon(Icons.delete_outline),
                  onPressed: () => surDommages([...dommages]..removeAt(i)),
                ),
              ],
            ),
          ),
      ],
    );
  }
}

class _DialogueDommage extends StatefulWidget {
  const _DialogueDommage({required this.auRetour});

  final bool auRetour;

  @override
  State<_DialogueDommage> createState() => _DialogueDommageState();
}

class _DialogueDommageState extends State<_DialogueDommage> {
  final _zone = TextEditingController();
  final _description = TextEditingController();
  Gravite _gravite = Gravite.leger;

  @override
  void dispose() {
    _zone.dispose();
    _description.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => AlertDialog(
    title: const Text('Nouveau dommage'),
    content: SingleChildScrollView(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Autocomplete<String>(
            optionsBuilder: (v) => zonesVehicule.where((z) => z.toLowerCase().contains(v.text.toLowerCase())),
            onSelected: (z) => _zone.text = z,
            fieldViewBuilder: (context, controleur, focus, valider) => TextField(
              controller: controleur,
              focusNode: focus,
              onChanged: (v) => _zone.text = v,
              decoration: const InputDecoration(labelText: 'Zone du véhicule'),
            ),
          ),
          const SizedBox(height: 12),
          TextField(
            controller: _description,
            maxLength: 255,
            decoration: const InputDecoration(labelText: 'Description (rayure, choc…)'),
          ),
          DropdownButtonFormField<Gravite>(
            initialValue: _gravite,
            decoration: const InputDecoration(labelText: 'Gravité'),
            items: [for (final g in Gravite.values) DropdownMenuItem(value: g, child: Text(g.libelle))],
            onChanged: (g) => setState(() => _gravite = g!),
          ),
        ],
      ),
    ),
    actions: [
      TextButton(onPressed: () => Navigator.pop(context), child: const Text('Annuler')),
      FilledButton(
        onPressed: () {
          if (_zone.text.trim().isEmpty) return;
          Navigator.pop(
            context,
            Dommage(
              zone: _zone.text.trim(),
              description: _description.text.trim(),
              gravite: _gravite,
              nouveau: widget.auRetour,
            ),
          );
        },
        child: const Text('Ajouter'),
      ),
    ],
  );
}

/// Affiche les états des lieux de départ et de retour, avec PV et photos.
/// Le gestionnaire peut déposer le PV signé (PDF) et ajouter des photos.
class SectionEtatsDesLieux extends StatelessWidget {
  const SectionEtatsDesLieux({super.key, required this.reservation, required this.client, this.surModification});

  final Reservation reservation;
  final bool client;
  final VoidCallback? surModification;

  Future<void> _ouvrir(BuildContext context, PieceJointe p) async {
    final messenger = ScaffoldMessenger.of(context);
    String? url;
    final ok = await executer(
      context,
      () async => url = await SessionScope.api(context).lienPiece(reservation.id, p.id, client: client),
    );
    if (!ok) return;
    if (url == null) {
      messenger.showSnackBar(const SnackBar(content: Text('Aperçu indisponible dans la démo (aucun serveur).')));
      return;
    }
    await launchUrl(Uri.parse(url!), mode: LaunchMode.externalApplication);
  }

  Future<void> _deposerPv(BuildContext context, MomentEdl moment) async {
    final api = SessionScope.api(context);
    final fichier = await FilePicker.pickFile(type: FileType.custom, allowedExtensions: ['pdf']);
    if (fichier == null || !context.mounted) return;
    final octets = await fichier.readAsBytes();
    if (!context.mounted) return;
    if (await executer(
      context,
      () => api.deposerPv(reservation.id, moment, octets, fichier.name),
      succes: 'PV enregistré.',
    )) {
      surModification?.call();
    }
  }

  Future<void> _ajouterPhoto(BuildContext context, MomentEdl moment) async {
    final api = SessionScope.api(context);
    final source = await showModalBottomSheet<ImageSource>(
      context: context,
      builder: (context) => SafeArea(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            ListTile(
              leading: const Icon(Icons.photo_camera_outlined),
              title: const Text('Prendre une photo'),
              onTap: () => Navigator.pop(context, ImageSource.camera),
            ),
            ListTile(
              leading: const Icon(Icons.photo_library_outlined),
              title: const Text('Choisir dans la galerie'),
              onTap: () => Navigator.pop(context, ImageSource.gallery),
            ),
          ],
        ),
      ),
    );
    if (source == null) return;
    final image = await ImagePicker().pickImage(source: source, maxWidth: 2000, imageQuality: 75);
    if (image == null || !context.mounted) return;
    final octets = await image.readAsBytes();
    if (!context.mounted) return;
    if (await executer(
      context,
      () => api.ajouterPhoto(reservation.id, moment, octets, image.name),
      succes: 'Photo ajoutée.',
    )) {
      surModification?.call();
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final depart = reservation.etatDesLieux(MomentEdl.depart);
    final retour = reservation.etatDesLieux(MomentEdl.retour);
    if (depart == null && retour == null) return const SizedBox.shrink();
    return Section(
      titre: 'États des lieux',
      enfants: [
        for (final e in [?depart, ?retour]) ...[
          Row(
            children: [
              Text(e.moment.libelle, style: theme.textTheme.titleSmall),
              const Spacer(),
              Text(dateHeure(e.realiseLe), style: theme.textTheme.bodySmall),
            ],
          ),
          const SizedBox(height: 4),
          Ligne('Compteur', km(e.kilometrage)),
          Padding(
            padding: const EdgeInsets.symmetric(vertical: 4),
            child: Row(
              children: [
                Expanded(
                  child: Text('Carburant', style: TextStyle(color: theme.colorScheme.onSurfaceVariant)),
                ),
                JaugeCarburant(e.carburant),
              ],
            ),
          ),
          if (e.proprete != null) Ligne('Propreté', e.proprete!.libelle),
          if (e.dommages.isEmpty) const Ligne('Dommages', 'Aucun'),
          for (final d in e.dommages)
            Padding(
              padding: const EdgeInsets.symmetric(vertical: 2),
              child: Row(
                children: [
                  Icon(Icons.car_crash_outlined, size: 18, color: d.nouveau ? theme.colorScheme.error : null),
                  const SizedBox(width: 8),
                  Expanded(child: Text('${d.libelle} (${d.gravite.libelle.toLowerCase()})')),
                  if (d.nouveau) Text('nouveau', style: TextStyle(color: theme.colorScheme.error)),
                ],
              ),
            ),
          if (e.observations != null && e.observations!.isNotEmpty) Ligne('Observations', e.observations!),
          const SizedBox(height: 6),
          Wrap(
            spacing: 8,
            runSpacing: 4,
            children: [
              if (e.pv != null)
                ActionChip(
                  avatar: const Icon(Icons.picture_as_pdf_outlined),
                  label: const Text('PV signé'),
                  onPressed: () => _ouvrir(context, e.pv!),
                ),
              for (final (i, p) in e.photos.indexed)
                ActionChip(
                  avatar: const Icon(Icons.photo_outlined),
                  label: Text('Photo ${i + 1}'),
                  onPressed: () => _ouvrir(context, p),
                ),
              if (!client) ...[
                ActionChip(
                  avatar: const Icon(Icons.upload_file),
                  label: Text(e.pv == null ? 'Déposer le PV (PDF)' : 'Remplacer le PV'),
                  onPressed: () => _deposerPv(context, e.moment),
                ),
                ActionChip(
                  avatar: const Icon(Icons.add_a_photo_outlined),
                  label: const Text('Photo'),
                  onPressed: () => _ajouterPhoto(context, e.moment),
                ),
              ],
            ],
          ),
          if (e != (retour ?? depart)) const Divider(height: 24),
        ],
      ],
    );
  }
}
