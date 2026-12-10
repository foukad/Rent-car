import 'package:material_ui/material_ui.dart';

import '../../api/api_exception.dart';
import '../../api/session_controller.dart';
import '../../config.dart';
import 'inscription_page.dart';

class ConnexionPage extends StatefulWidget {
  const ConnexionPage({super.key});

  @override
  State<ConnexionPage> createState() => _ConnexionPageState();
}

class _ConnexionPageState extends State<ConnexionPage> {
  final _form = GlobalKey<FormState>();
  final _email = TextEditingController();
  final _motDePasse = TextEditingController();
  bool _envoi = false;
  bool _masque = true;
  String? _erreur;

  @override
  void dispose() {
    _email.dispose();
    _motDePasse.dispose();
    super.dispose();
  }

  Future<void> _connecter() async {
    if (!_form.currentState!.validate()) return;
    setState(() {
      _envoi = true;
      _erreur = null;
    });
    try {
      await SessionScope.of(context).connecter(_email.text, _motDePasse.text);
    } on ApiException catch (e) {
      if (mounted) setState(() => _erreur = e.message);
    } finally {
      if (mounted) setState(() => _envoi = false);
    }
  }

  void _demo(String email, String motDePasse) {
    _email.text = email;
    _motDePasse.text = motDePasse;
    _connecter();
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Scaffold(
      body: SafeArea(
        child: Center(
          child: SingleChildScrollView(
            padding: const EdgeInsets.all(24),
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 420),
              child: Form(
                key: _form,
                child: AutofillGroup(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      Icon(Icons.directions_car_filled, size: 64, color: theme.colorScheme.primary),
                      const SizedBox(height: 12),
                      Text('Location Véhicules', textAlign: TextAlign.center, style: theme.textTheme.headlineSmall),
                      const SizedBox(height: 4),
                      Text(
                        'Clients et gestionnaires, un seul compte',
                        textAlign: TextAlign.center,
                        style: TextStyle(color: theme.colorScheme.onSurfaceVariant),
                      ),
                      const SizedBox(height: 32),
                      TextFormField(
                        controller: _email,
                        decoration: const InputDecoration(labelText: 'E-mail', prefixIcon: Icon(Icons.mail_outline)),
                        keyboardType: TextInputType.emailAddress,
                        autofillHints: const [AutofillHints.email],
                        textInputAction: TextInputAction.next,
                        validator: (v) => (v == null || !v.contains('@')) ? 'E-mail invalide' : null,
                      ),
                      const SizedBox(height: 16),
                      TextFormField(
                        controller: _motDePasse,
                        obscureText: _masque,
                        autofillHints: const [AutofillHints.password],
                        decoration: InputDecoration(
                          labelText: 'Mot de passe',
                          prefixIcon: const Icon(Icons.lock_outline),
                          suffixIcon: IconButton(
                            icon: Icon(_masque ? Icons.visibility : Icons.visibility_off),
                            onPressed: () => setState(() => _masque = !_masque),
                          ),
                        ),
                        onFieldSubmitted: (_) => _connecter(),
                        validator: (v) => (v == null || v.isEmpty) ? 'Obligatoire' : null,
                      ),
                      if (_erreur != null) ...[
                        const SizedBox(height: 16),
                        Text(_erreur!, style: TextStyle(color: theme.colorScheme.error)),
                      ],
                      const SizedBox(height: 24),
                      FilledButton(
                        onPressed: _envoi ? null : _connecter,
                        style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(48)),
                        child: _envoi
                            ? const SizedBox(height: 20, width: 20, child: CircularProgressIndicator(strokeWidth: 2))
                            : const Text('Se connecter'),
                      ),
                      const SizedBox(height: 12),
                      TextButton(
                        onPressed: () =>
                            Navigator.push(context, MaterialPageRoute(builder: (_) => const InscriptionPage())),
                        child: const Text('Nouveau client ? Créer un compte'),
                      ),
                      if (modeDemo) ...[
                        const SizedBox(height: 16),
                        Card(
                          child: Padding(
                            padding: const EdgeInsets.all(16),
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.stretch,
                              children: [
                                Text('Version de démonstration', style: theme.textTheme.titleSmall),
                                const SizedBox(height: 4),
                                Text(
                                  'Données simulées, remises à zéro au rechargement de la page.',
                                  style: TextStyle(color: theme.colorScheme.onSurfaceVariant),
                                ),
                                const SizedBox(height: 12),
                                OutlinedButton.icon(
                                  icon: const Icon(Icons.person_outline),
                                  label: const Text('Essayer en client'),
                                  onPressed: _envoi ? null : () => _demo('marie.martin@example.com', 'client123'),
                                ),
                                const SizedBox(height: 8),
                                OutlinedButton.icon(
                                  icon: const Icon(Icons.admin_panel_settings_outlined),
                                  label: const Text('Essayer en gestionnaire'),
                                  onPressed: _envoi ? null : () => _demo('gestionnaire@agence.fr', 'gestion123'),
                                ),
                              ],
                            ),
                          ),
                        ),
                      ],
                    ],
                  ),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
