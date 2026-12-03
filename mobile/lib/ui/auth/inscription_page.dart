import 'package:material_ui/material_ui.dart';

import '../../api/api_exception.dart';
import '../../api/session_controller.dart';
import '../../modeles/modeles.dart';
import '../commun/format.dart';

class InscriptionPage extends StatefulWidget {
  const InscriptionPage({super.key});

  @override
  State<InscriptionPage> createState() => _InscriptionPageState();
}

class _InscriptionPageState extends State<InscriptionPage> {
  final _form = GlobalKey<FormState>();
  final _champs = {
    for (final c in ['prenom', 'nom', 'email', 'telephone', 'numeroPermis', 'motDePasse']) c: TextEditingController(),
  };
  DateTime? _datePermis;
  bool _envoi = false;
  ApiException? _erreur;

  @override
  void dispose() {
    for (final c in _champs.values) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _choisirDatePermis() async {
    final d = await showDatePicker(
      context: context,
      initialDate: _datePermis ?? DateTime(DateTime.now().year - 3),
      firstDate: DateTime(1950),
      lastDate: DateTime.now(),
      helpText: 'Date d\'obtention du permis',
    );
    if (d != null) setState(() => _datePermis = d);
  }

  Future<void> _inscrire() async {
    if (!_form.currentState!.validate()) return;
    if (_datePermis == null) {
      setState(() => _erreur = ApiException(400, 'Indiquez la date d\'obtention du permis.'));
      return;
    }
    setState(() {
      _envoi = true;
      _erreur = null;
    });
    final session = SessionScope.of(context);
    final navigator = Navigator.of(context);
    try {
      await session.inscrire({
        for (final e in _champs.entries) e.key: e.value.text.trim(),
        'datePermis': dateApi(_datePermis!),
      });
      navigator.popUntil((r) => r.isFirst);
    } on ApiException catch (e) {
      if (mounted) setState(() => _erreur = e);
    } finally {
      if (mounted) setState(() => _envoi = false);
    }
  }

  Widget _champ(
    String cle,
    String libelle, {
    TextInputType? clavier,
    bool secret = false,
    String? Function(String)? valider,
    List<String>? autofill,
  }) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 14),
      child: TextFormField(
        controller: _champs[cle],
        decoration: InputDecoration(labelText: libelle, errorText: _erreur?.erreurs[cle]),
        keyboardType: clavier,
        obscureText: secret,
        autofillHints: autofill,
        textInputAction: TextInputAction.next,
        validator: (v) {
          final t = (v ?? '').trim();
          if (t.isEmpty) return 'Obligatoire';
          return valider?.call(t);
        },
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Créer mon compte')),
      body: Form(
        key: _form,
        child: ListView(
          padding: const EdgeInsets.all(20),
          children: [
            Row(
              children: [
                Expanded(child: _champ('prenom', 'Prénom', autofill: const [AutofillHints.givenName])),
                const SizedBox(width: 12),
                Expanded(child: _champ('nom', 'Nom', autofill: const [AutofillHints.familyName])),
              ],
            ),
            _champ(
              'email',
              'E-mail',
              clavier: TextInputType.emailAddress,
              autofill: const [AutofillHints.email],
              valider: (v) => v.contains('@') ? null : 'E-mail invalide',
            ),
            _champ(
              'telephone',
              'Téléphone',
              clavier: TextInputType.phone,
              autofill: const [AutofillHints.telephoneNumber],
            ),
            _champ('numeroPermis', 'N° de permis de conduire'),
            Padding(
              padding: const EdgeInsets.only(bottom: 14),
              child: InkWell(
                onTap: _choisirDatePermis,
                child: InputDecorator(
                  decoration: InputDecoration(
                    labelText: 'Date d\'obtention du permis',
                    suffixIcon: const Icon(Icons.calendar_today),
                    errorText: _erreur?.erreurs['datePermis'],
                  ),
                  child: Text(_datePermis == null ? 'Choisir…' : date(_datePermis)),
                ),
              ),
            ),
            _champ(
              'motDePasse',
              'Mot de passe (8 caractères min.)',
              secret: true,
              autofill: const [AutofillHints.newPassword],
              valider: (v) => v.length < 8 ? '8 caractères minimum' : null,
            ),
            if (_erreur != null && _erreur!.erreurs.isEmpty)
              Padding(
                padding: const EdgeInsets.only(bottom: 12),
                child: Text(_erreur!.message, style: TextStyle(color: Theme.of(context).colorScheme.error)),
              ),
            FilledButton(
              onPressed: _envoi ? null : _inscrire,
              style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(48)),
              child: Text(_envoi ? 'Création…' : 'Créer mon compte'),
            ),
            const SizedBox(height: 8),
            Text(
              'Si vous avez déjà loué chez nous, utilisez le même e-mail et le même n° de permis : '
              'votre historique sera retrouvé.',
              style: Theme.of(context).textTheme.bodySmall,
            ),
          ],
        ),
      ),
    );
  }
}
