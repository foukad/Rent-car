import 'dart:convert';

import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

/// Backend simulé en mémoire, utilisé quand l'application est compilée avec
/// `--dart-define=API_URL=demo` (version publiée sur GitHub Pages).
///
/// Il reproduit les endpoints de l'API Spring Boot avec les mêmes formats JSON
/// et les mêmes règles tarifaires (200 km/jour inclus, 0,25 €/km sup., retard x1,5).
/// Les données repartent de zéro à chaque rechargement de la page.
http.Client creerClientDemo() => MockClient(_DemoBackend().traiter);

class _DemoBackend {
  _DemoBackend() {
    _initialiser();
  }

  static const _kmInclusParJour = 200;
  static const _prixKmSup = 0.25;
  static const _majorationRetard = 1.5;

  final _comptes = <String, Map<String, dynamic>>{};
  final _clients = <int, Map<String, dynamic>>{};
  final _vehicules = <int, Map<String, dynamic>>{};
  final _reservations = <int, Map<String, dynamic>>{};
  int _seqClient = 10;
  int _seqReservation = 100;

  // ---------------------------------------------------------------- Données

  void _initialiser() {
    void vehicule(int id, String immat, String marque, String modele, String type, String carburant,
        {int? places, double? volume, required int km, required double tarif, required double caution, String statut = 'DISPONIBLE'}) {
      _vehicules[id] = {
        'id': id,
        'immatriculation': immat,
        'marque': marque,
        'modele': modele,
        'type': type,
        'carburant': carburant,
        'places': places,
        'volumeM3': volume,
        'kilometrage': km,
        'tarifJournalier': tarif,
        'caution': caution,
        'statut': statut,
      };
    }

    vehicule(1, 'AB-123-CD', 'Renault', 'Clio', 'VOITURE', 'ESSENCE', places: 5, km: 32150, tarif: 39, caution: 800);
    vehicule(2, 'EF-456-GH', 'Peugeot', '308', 'VOITURE', 'DIESEL', places: 5, km: 54800, tarif: 49, caution: 1000);
    vehicule(3, 'IJ-789-KL', 'Tesla', 'Model 3', 'VOITURE', 'ELECTRIQUE', places: 5, km: 18900, tarif: 89, caution: 2000);
    vehicule(4, 'MN-012-OP', 'Toyota', 'Yaris Hybride', 'VOITURE', 'HYBRIDE', places: 5, km: 41200, tarif: 45, caution: 900);
    vehicule(5, 'QR-345-ST', 'Renault', 'Kangoo', 'UTILITAIRE', 'DIESEL', volume: 3.3, km: 76500, tarif: 55, caution: 1200);
    vehicule(6, 'UV-678-WX', 'Citroën', 'Jumper', 'UTILITAIRE', 'DIESEL', volume: 12, km: 98100, tarif: 79, caution: 1500);
    vehicule(7, 'YZ-901-AB', 'Volkswagen', 'Golf', 'VOITURE', 'ESSENCE', places: 5, km: 63400, tarif: 52, caution: 1000, statut: 'MAINTENANCE');

    _clients[1] = {
      'id': 1, 'nom': 'Martin', 'prenom': 'Marie', 'email': 'marie.martin@example.com', 'telephone': '06 12 34 56 78',
      'adresse': '12 rue des Lilas, 75011 Paris', 'numeroPermis': '12AB34567', 'datePermis': '2015-06-20',
    };
    _clients[2] = {
      'id': 2, 'nom': 'Benali', 'prenom': 'Karim', 'email': 'karim.benali@example.com', 'telephone': '06 98 76 54 32',
      'adresse': '5 avenue Foch, 69006 Lyon', 'numeroPermis': '98ZY76543', 'datePermis': '2010-03-02',
    };
    _comptes['gestionnaire@agence.fr'] = {'motDePasse': 'gestion123', 'role': 'GESTIONNAIRE', 'nom': 'Gestionnaire Agence'};
    _comptes['marie.martin@example.com'] = {'motDePasse': 'client123', 'role': 'CLIENT', 'nom': 'Marie Martin', 'clientId': 1};
    _comptes['karim.benali@example.com'] = {'motDePasse': 'client123', 'role': 'CLIENT', 'nom': 'Karim Benali', 'clientId': 2};

    final j = _aujourdhui();
    // En cours, retour attendu aujourd'hui.
    final r1 = _creerReservation(clientId: 2, vehiculeId: 2, debut: j.subtract(const Duration(days: 3)), fin: j);
    r1['statut'] = 'EN_COURS';
    r1['kmDepart'] = 54800 - 620;
    r1['dateDepart'] = _dateHeure(j.subtract(const Duration(days: 3)));
    _vehicules[2]!['statut'] = 'LOUE';
    _paiement(r1, 'CARTE', 'ACOMPTE', 50);
    _paiement(r1, 'CARTE', 'CAUTION', 1000);
    // Départ prévu aujourd'hui.
    final r2 = _creerReservation(clientId: 1, vehiculeId: 1, debut: j, fin: j.add(const Duration(days: 4)));
    _paiement(r2, 'CARTE', 'ACOMPTE', 40);
    // À venir.
    _creerReservation(clientId: 1, vehiculeId: 5, debut: j.add(const Duration(days: 10)), fin: j.add(const Duration(days: 12)),
        notes: 'Déménagement');
    // Terminée le mois dernier.
    final r4 = _creerReservation(clientId: 1, vehiculeId: 4, debut: j.subtract(const Duration(days: 20)), fin: j.subtract(const Duration(days: 17)));
    r4.addAll({
      'statut': 'TERMINEE', 'kmDepart': 40500, 'dateDepart': _dateHeure(j.subtract(const Duration(days: 20))), 'kmRetour': 41200,
      'dateRetourEffective': _date(j.subtract(const Duration(days: 17))), 'kmParcourus': 700, 'etatRetour': 'RAS',
    });
    _paiement(r4, 'CARTE', 'SOLDE', 135);
  }

  // ---------------------------------------------------------------- Routage

  Future<http.Response> traiter(http.Request req) async {
    await Future<void>.delayed(const Duration(milliseconds: 150));
    try {
      final corps = req.body.isEmpty ? null : jsonDecode(req.body);
      return _json(200, _router(req.method, req.url.path, req.url.queryParameters, corps, req.headers['Authorization']));
    } on _Erreur catch (e) {
      return _json(e.statut, {'title': 'Erreur', 'detail': e.message, if (e.erreurs.isNotEmpty) 'erreurs': e.erreurs});
    }
  }

  dynamic _router(String m, String chemin, Map<String, String> q, dynamic corps, String? auth) {
    final s = chemin.split('/').where((p) => p.isNotEmpty).toList();
    if (s.isEmpty || s[0] != 'api') throw _Erreur(404, 'Ressource introuvable.');
    final p = s.sublist(1);

    // Public
    if (m == 'POST' && _eq(p, ['auth', 'connexion'])) return _connexion(corps as Map);
    if (m == 'POST' && _eq(p, ['auth', 'inscription'])) return _inscription(corps as Map);
    if (m == 'GET' && _eq(p, ['vehicules', 'disponibles'])) return _disponibles(q);

    final compte = _compte(auth);

    // Espace client
    if (p[0] == 'moi') {
      final clientId = compte['clientId'] as int? ?? (throw _Erreur(403, 'Accès réservé aux clients.'));
      if (m == 'GET' && p.length == 1) return _clients[clientId];
      if (m == 'GET' && _eq(p, ['moi', 'reservations'])) {
        return _liste(_reservations.values.where((r) => r['clientId'] == clientId));
      }
      if (m == 'POST' && _eq(p, ['moi', 'reservations'])) return _reserver(clientId, corps as Map);
      if (p.length >= 3 && p[1] == 'reservations') {
        final r = _reservation(int.parse(p[2]));
        if (r['clientId'] != clientId) throw _Erreur(404, 'Réservation introuvable.');
        if (m == 'GET' && p.length == 3) return _detail(r);
        if (m == 'POST' && p.length == 4 && p[3] == 'annulation') return _annuler(r);
      }
      throw _Erreur(404, 'Ressource introuvable.');
    }

    if (compte['role'] != 'GESTIONNAIRE') throw _Erreur(403, 'Accès refusé pour ce compte.');

    if (m == 'GET' && _eq(p, ['tableau-de-bord'])) return _tableauDeBord();
    if (m == 'GET' && _eq(p, ['vehicules'])) return _vehicules.values.toList();
    if (m == 'PUT' && p.length == 2 && p[0] == 'vehicules') {
      final v = _vehicules[int.parse(p[1])] ?? (throw _Erreur(404, 'Véhicule introuvable.'));
      v['statut'] = (corps as Map)['statut'];
      return v;
    }
    if (p[0] == 'reservations') {
      if (m == 'GET' && p.length == 1) {
        return _liste(_reservations.values.where((r) => q['statut'] == null || r['statut'] == q['statut']));
      }
      final r = _reservation(int.parse(p[1]));
      if (m == 'GET' && p.length == 2) return _detail(r);
      if (m == 'POST' && p.length == 3) {
        return switch (p[2]) {
          'depart' => _depart(r),
          'retour' => _retour(r, corps as Map),
          'annulation' => _annuler(r),
          'paiements' => _payer(r, corps as Map),
          _ => throw _Erreur(404, 'Ressource introuvable.'),
        };
      }
    }
    throw _Erreur(404, 'Ressource introuvable.');
  }

  // ---------------------------------------------------------------- Authentification

  Map<String, dynamic> _session(String email) {
    final c = _comptes[email]!;
    return {
      'jeton': 'demo:$email',
      'expireLe': DateTime.now().add(const Duration(hours: 8)).toUtc().toIso8601String(),
      'role': c['role'],
      'nom': c['nom'],
      'email': email,
      'clientId': c['clientId'],
    };
  }

  Map<String, dynamic> _compte(String? auth) {
    final email = auth?.startsWith('Bearer demo:') == true ? auth!.substring('Bearer demo:'.length) : null;
    final c = email == null ? null : _comptes[email];
    if (c == null) throw _Erreur(401, 'Session expirée, reconnectez-vous.');
    return c;
  }

  Map<String, dynamic> _connexion(Map corps) {
    final email = (corps['email'] as String? ?? '').toLowerCase();
    final c = _comptes[email];
    if (c == null || c['motDePasse'] != corps['motDePasse']) throw _Erreur(401, 'Email ou mot de passe incorrect.');
    return _session(email);
  }

  Map<String, dynamic> _inscription(Map corps) {
    final email = (corps['email'] as String? ?? '').trim().toLowerCase();
    if (email.isEmpty || !email.contains('@')) throw _Erreur(400, 'Données invalides.', {'email': 'Email invalide'});
    if (_comptes.containsKey(email)) throw _Erreur(409, 'Un compte existe déjà avec cet email.');
    final id = ++_seqClient;
    _clients[id] = {
      'id': id,
      'nom': corps['nom'] ?? '',
      'prenom': corps['prenom'] ?? '',
      'email': email,
      'telephone': corps['telephone'] ?? '',
      'adresse': corps['adresse'],
      'numeroPermis': corps['numeroPermis'] ?? '',
      'datePermis': corps['datePermis'] ?? '2020-01-01',
    };
    _comptes[email] = {
      'motDePasse': corps['motDePasse'],
      'role': 'CLIENT',
      'nom': '${corps['prenom'] ?? ''} ${corps['nom'] ?? ''}'.trim(),
      'clientId': id,
    };
    return _session(email);
  }

  // ---------------------------------------------------------------- Catalogue

  List<Map<String, dynamic>> _disponibles(Map<String, String> q) {
    final debut = DateTime.parse(q['debut']!);
    final fin = DateTime.parse(q['fin']!);
    return _vehicules.values
        .where((v) => v['statut'] != 'MAINTENANCE' && v['statut'] != 'HORS_SERVICE')
        .where((v) => q['type'] == null || v['type'] == q['type'])
        .where((v) => !_occupe(v['id'] as int, debut, fin))
        .toList();
  }

  /// Chevauchement strict : même jour de départ et de retour = conflit.
  bool _occupe(int vehiculeId, DateTime debut, DateTime fin) => _reservations.values.any((r) =>
      r['vehiculeId'] == vehiculeId &&
      (r['statut'] == 'RESERVEE' || r['statut'] == 'EN_COURS') &&
      !DateTime.parse(r['dateDebut'] as String).isAfter(fin) &&
      !DateTime.parse(r['dateFin'] as String).isBefore(debut));

  // ---------------------------------------------------------------- Réservations

  Map<String, dynamic> _creerReservation(
      {required int clientId, required int vehiculeId, required DateTime debut, required DateTime fin, String? notes}) {
    final v = _vehicules[vehiculeId]!;
    final id = ++_seqReservation;
    final jours = _jours(debut, fin);
    final r = <String, dynamic>{
      'id': id,
      'reference': 'LOC-${DateTime.now().year}-${id.toString().padLeft(5, '0')}',
      'statut': 'RESERVEE',
      'clientId': clientId,
      'vehiculeId': vehiculeId,
      'dateDebut': _date(debut),
      'dateFin': _date(fin),
      'tarifJournalier': v['tarifJournalier'],
      'montantPrevu': (v['tarifJournalier'] as num) * jours,
      'caution': v['caution'],
      'kmDepart': null,
      'dateDepart': null,
      'kmRetour': null,
      'dateRetourEffective': null,
      'kmParcourus': null,
      'fraisRetard': 0.0,
      'fraisKilometrage': 0.0,
      'fraisDommages': 0.0,
      'etatRetour': null,
      'notes': notes,
      'paiements': <Map<String, dynamic>>[],
    };
    _reservations[id] = r;
    return r;
  }

  Map<String, dynamic> _reserver(int clientId, Map corps) {
    final debut = DateTime.parse(corps['dateDebut'] as String);
    final fin = DateTime.parse(corps['dateFin'] as String);
    final vehiculeId = (corps['vehiculeId'] as num).toInt();
    if (debut.isBefore(_aujourdhui())) throw _Erreur(400, 'La date de début ne peut pas être dans le passé.');
    if (fin.isBefore(debut)) throw _Erreur(400, 'La date de fin doit suivre la date de début.');
    final v = _vehicules[vehiculeId] ?? (throw _Erreur(404, 'Véhicule introuvable.'));
    if (v['statut'] == 'MAINTENANCE' || v['statut'] == 'HORS_SERVICE') {
      throw _Erreur(409, 'Ce véhicule n\'est pas disponible à la location.');
    }
    if (_occupe(vehiculeId, debut, fin)) throw _Erreur(409, 'Ce véhicule est déjà réservé sur cette période.');
    return _detail(_creerReservation(clientId: clientId, vehiculeId: vehiculeId, debut: debut, fin: fin, notes: corps['notes'] as String?));
  }

  Map<String, dynamic> _annuler(Map<String, dynamic> r) {
    if (r['statut'] != 'RESERVEE') throw _Erreur(409, 'Seule une réservation non commencée peut être annulée.');
    r['statut'] = 'ANNULEE';
    return _detail(r);
  }

  Map<String, dynamic> _depart(Map<String, dynamic> r) {
    if (r['statut'] != 'RESERVEE') throw _Erreur(409, 'Le départ n\'est possible que pour une réservation à venir.');
    final v = _vehicules[r['vehiculeId']]!;
    if (v['statut'] == 'LOUE') throw _Erreur(409, 'Le véhicule est encore en location.');
    r['statut'] = 'EN_COURS';
    r['kmDepart'] = v['kilometrage'];
    r['dateDepart'] = _dateHeure(DateTime.now());
    v['statut'] = 'LOUE';
    return _detail(r);
  }

  Map<String, dynamic> _retour(Map<String, dynamic> r, Map corps) {
    if (r['statut'] != 'EN_COURS') throw _Erreur(409, 'Le retour n\'est possible que pour une location en cours.');
    final kmRetour = (corps['kmRetour'] as num).toInt();
    final kmDepart = r['kmDepart'] as int;
    if (kmRetour < kmDepart) {
      throw _Erreur(400, 'Données invalides.', {'kmRetour': 'Doit être supérieur au kilométrage de départ ($kmDepart km)'});
    }
    final dateRetour = DateTime.parse(corps['dateRetour'] as String);
    final debut = DateTime.parse(r['dateDebut'] as String);
    final fin = DateTime.parse(r['dateFin'] as String);
    final tarif = (r['tarifJournalier'] as num).toDouble();
    final joursEffectifs = _jours(debut, dateRetour.isAfter(fin) ? dateRetour : fin);
    final kmParcourus = kmRetour - kmDepart;
    final kmSup = kmParcourus - joursEffectifs * _kmInclusParJour;
    final joursRetard = dateRetour.isAfter(fin) ? dateRetour.difference(fin).inDays : 0;

    r.addAll({
      'statut': 'TERMINEE',
      'kmRetour': kmRetour,
      'dateRetourEffective': _date(dateRetour),
      'kmParcourus': kmParcourus,
      'fraisKilometrage': kmSup > 0 ? kmSup * _prixKmSup : 0.0,
      'fraisRetard': joursRetard * tarif * _majorationRetard,
      'fraisDommages': (corps['fraisDommages'] as num?)?.toDouble() ?? 0.0,
      'etatRetour': corps['etatRetour'],
    });
    final v = _vehicules[r['vehiculeId']]!;
    v['kilometrage'] = kmRetour;
    v['statut'] = corps['mettreEnMaintenance'] == true ? 'MAINTENANCE' : 'DISPONIBLE';
    return _detail(r);
  }

  Map<String, dynamic> _payer(Map<String, dynamic> r, Map corps) {
    final montant = (corps['montant'] as num).toDouble();
    if (montant <= 0) throw _Erreur(400, 'Données invalides.', {'montant': 'Doit être positif'});
    _paiement(r, corps['mode'] as String, corps['type'] as String, montant, corps['commentaire'] as String?);
    return _detail(r);
  }

  void _paiement(Map<String, dynamic> r, String mode, String type, double montant, [String? commentaire]) {
    (r['paiements'] as List).add({
      'id': (r['paiements'] as List).length + 1,
      'montant': montant,
      'mode': mode,
      'type': type,
      'date': _dateHeure(DateTime.now()),
      'commentaire': commentaire,
    });
  }

  // ---------------------------------------------------------------- Tableau de bord

  Map<String, dynamic> _tableauDeBord() {
    final j = _aujourdhui();
    final debutMois = DateTime(j.year, j.month);
    int nb(String statut) => _vehicules.values.where((v) => v['statut'] == statut).length;
    final actives = _reservations.values.where((r) => r['statut'] != 'ANNULEE');
    final ca = _reservations.values
        .expand((r) => (r['paiements'] as List).cast<Map<String, dynamic>>())
        .where((p) => p['type'] == 'ACOMPTE' || p['type'] == 'SOLDE')
        .where((p) => !DateTime.parse(p['date'] as String).isBefore(debutMois))
        .fold<double>(0, (s, p) => s + (p['montant'] as num));
    final loues = nb('LOUE');
    final total = _vehicules.length;
    return {
      'vehiculesTotal': total,
      'vehiculesDisponibles': nb('DISPONIBLE'),
      'vehiculesLoues': loues,
      'vehiculesMaintenance': nb('MAINTENANCE'),
      'locationsEnCours': actives.where((r) => r['statut'] == 'EN_COURS').length,
      'reservationsAVenir': actives.where((r) => r['statut'] == 'RESERVEE').length,
      'chiffreAffairesMois': ca,
      'tauxOccupation': total == 0 ? 0 : (loues * 100 / total).round(),
      'departsDuJour': _liste(actives.where((r) => r['statut'] == 'RESERVEE' && r['dateDebut'] == _date(j))),
      'retoursAttendus': _liste(actives.where((r) => r['statut'] == 'EN_COURS' && !DateTime.parse(r['dateFin'] as String).isAfter(j))),
    };
  }

  // ---------------------------------------------------------------- Représentations

  Map<String, dynamic> _reservation(int id) => _reservations[id] ?? (throw _Erreur(404, 'Réservation introuvable.'));

  String _nomClient(int id) {
    final c = _clients[id]!;
    return '${c['prenom']} ${c['nom']}';
  }

  String _libelleVehicule(int id) {
    final v = _vehicules[id]!;
    return '${v['marque']} ${v['modele']}';
  }

  List<Map<String, dynamic>> _liste(Iterable<Map<String, dynamic>> rs) {
    final l = rs.toList()..sort((a, b) => (b['dateDebut'] as String).compareTo(a['dateDebut'] as String));
    return l
        .map((r) => {
              'id': r['id'],
              'reference': r['reference'],
              'statut': r['statut'],
              'client': _nomClient(r['clientId'] as int),
              'vehicule': _libelleVehicule(r['vehiculeId'] as int),
              'dateDebut': r['dateDebut'],
              'dateFin': r['dateFin'],
            })
        .toList();
  }

  Map<String, dynamic> _detail(Map<String, dynamic> r) {
    final paiements = (r['paiements'] as List).cast<Map<String, dynamic>>();
    double somme(String type) => paiements.where((p) => p['type'] == type).fold(0.0, (s, p) => s + (p['montant'] as num));
    final total = (r['montantPrevu'] as num) + (r['fraisRetard'] as num) + (r['fraisKilometrage'] as num) + (r['fraisDommages'] as num);
    final regle = somme('ACOMPTE') + somme('SOLDE');
    return {
      ...r,
      'client': _nomClient(r['clientId'] as int),
      'vehicule': _libelleVehicule(r['vehiculeId'] as int),
      'montantTotal': total,
      'montantRegle': regle,
      'resteAPayer': r['statut'] == 'ANNULEE' ? 0.0 : (total - regle).clamp(0, double.infinity),
      'cautionDetenue': somme('CAUTION') - somme('RESTITUTION_CAUTION'),
    };
  }

  // ---------------------------------------------------------------- Utilitaires

  static bool _eq(List<String> a, List<String> b) => a.length == b.length && List.generate(a.length, (i) => a[i] == b[i]).every((x) => x);

  static DateTime _aujourdhui() {
    final n = DateTime.now();
    return DateTime(n.year, n.month, n.day);
  }

  static int _jours(DateTime debut, DateTime fin) {
    final n = fin.difference(debut).inDays;
    return n < 1 ? 1 : n;
  }

  static String _date(DateTime d) =>
      '${d.year.toString().padLeft(4, '0')}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';

  static String _dateHeure(DateTime d) => '${_date(d)}T${d.hour.toString().padLeft(2, '0')}:${d.minute.toString().padLeft(2, '0')}:00';

  static http.Response _json(int statut, Object? corps) => http.Response.bytes(
        utf8.encode(jsonEncode(corps)),
        statut,
        headers: {'content-type': 'application/json; charset=utf-8'},
      );
}

class _Erreur implements Exception {
  _Erreur(this.statut, this.message, [this.erreurs = const {}]);

  final int statut;
  final String message;
  final Map<String, String> erreurs;
}
