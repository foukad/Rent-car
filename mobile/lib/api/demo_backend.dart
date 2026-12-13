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
  static const _prixHuitiemeCarburant = 15.0;

  final _comptes = <String, Map<String, dynamic>>{};
  final _clients = <int, Map<String, dynamic>>{};
  final _vehicules = <int, Map<String, dynamic>>{};
  final _reservations = <int, Map<String, dynamic>>{};
  final _notifications = <Map<String, dynamic>>[];
  int _seqClient = 10;
  int _seqReservation = 100;
  int _seqId = 1000;

  // ---------------------------------------------------------------- Données

  void _initialiser() {
    void vehicule(
      int id,
      String immat,
      String marque,
      String modele,
      String type,
      String carburant, {
      int? places,
      double? volume,
      required int km,
      required double tarif,
      required double caution,
      String statut = 'DISPONIBLE',
    }) {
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
    vehicule(
      3,
      'IJ-789-KL',
      'Tesla',
      'Model 3',
      'VOITURE',
      'ELECTRIQUE',
      places: 5,
      km: 18900,
      tarif: 89,
      caution: 2000,
    );
    vehicule(
      4,
      'MN-012-OP',
      'Toyota',
      'Yaris Hybride',
      'VOITURE',
      'HYBRIDE',
      places: 5,
      km: 41200,
      tarif: 45,
      caution: 900,
    );
    vehicule(
      5,
      'QR-345-ST',
      'Renault',
      'Kangoo',
      'UTILITAIRE',
      'DIESEL',
      volume: 3.3,
      km: 76500,
      tarif: 55,
      caution: 1200,
    );
    vehicule(
      6,
      'UV-678-WX',
      'Citroën',
      'Jumper',
      'UTILITAIRE',
      'DIESEL',
      volume: 12,
      km: 98100,
      tarif: 79,
      caution: 1500,
    );
    vehicule(
      7,
      'YZ-901-AB',
      'Volkswagen',
      'Golf',
      'VOITURE',
      'ESSENCE',
      places: 5,
      km: 63400,
      tarif: 52,
      caution: 1000,
      statut: 'MAINTENANCE',
    );

    _clients[1] = {
      'id': 1,
      'nom': 'Martin',
      'prenom': 'Marie',
      'email': 'marie.martin@example.com',
      'telephone': '06 12 34 56 78',
      'adresse': '12 rue des Lilas, 75011 Paris',
      'numeroPermis': '12AB34567',
      'datePermis': '2015-06-20',
    };
    _clients[2] = {
      'id': 2,
      'nom': 'Benali',
      'prenom': 'Karim',
      'email': 'karim.benali@example.com',
      'telephone': '06 98 76 54 32',
      'adresse': '5 avenue Foch, 69006 Lyon',
      'numeroPermis': '98ZY76543',
      'datePermis': '2010-03-02',
    };
    _comptes['gestionnaire@agence.fr'] = {
      'motDePasse': 'gestion123',
      'role': 'GESTIONNAIRE',
      'nom': 'Gestionnaire Agence',
    };
    _comptes['marie.martin@example.com'] = {
      'motDePasse': 'client123',
      'role': 'CLIENT',
      'nom': 'Marie Martin',
      'clientId': 1,
    };
    _comptes['karim.benali@example.com'] = {
      'motDePasse': 'client123',
      'role': 'CLIENT',
      'nom': 'Karim Benali',
      'clientId': 2,
    };

    final j = _aujourdhui();
    // En cours, retour attendu aujourd'hui.
    final r1 = _creerReservation(clientId: 2, vehiculeId: 2, debut: j.subtract(const Duration(days: 3)), fin: j);
    r1['statut'] = 'EN_COURS';
    r1['kmDepart'] = 54800 - 620;
    r1['dateDepart'] = _dateHeure(j.subtract(const Duration(days: 3)));
    _vehicules[2]!['statut'] = 'LOUE';
    _paiement(r1, 'CARTE', 'ACOMPTE', 50);
    _enregistrerEdl(r1, 'DEPART', {
      'kilometrage': 54800 - 620,
      'carburant': 8,
      'proprete': 'PROPRE',
      'dommages': [
        {'zone': 'Pare-chocs arrière', 'description': 'Rayure de 5 cm', 'gravite': 'LEGER'},
      ],
      'observations': 'Plein fait, véhicule propre.',
    }, realiseLe: j.subtract(const Duration(days: 3)));
    _transaction(r1, 'CAUTION', 1000);
    // Départ prévu aujourd'hui.
    final r2 = _creerReservation(clientId: 1, vehiculeId: 1, debut: j, fin: j.add(const Duration(days: 4)));
    _paiement(r2, 'CARTE', 'ACOMPTE', 40);
    // À venir.
    _creerReservation(
      clientId: 1,
      vehiculeId: 5,
      debut: j.add(const Duration(days: 10)),
      fin: j.add(const Duration(days: 12)),
      notes: 'Déménagement',
    );
    // Terminée le mois dernier.
    final r4 = _creerReservation(
      clientId: 1,
      vehiculeId: 4,
      debut: j.subtract(const Duration(days: 20)),
      fin: j.subtract(const Duration(days: 17)),
    );
    r4.addAll({
      'statut': 'TERMINEE',
      'kmDepart': 40500,
      'dateDepart': _dateHeure(j.subtract(const Duration(days: 20))),
      'kmRetour': 41200,
      'dateRetourEffective': _date(j.subtract(const Duration(days: 17))),
      'kmParcourus': 700,
      'etatRetour': 'RAS',
    });
    _paiement(r4, 'CARTE', 'SOLDE', 135);

    _notifier(
      r2,
      true,
      'Réservation confirmée ${r2['reference']}',
      'Votre réservation de la Renault Clio est confirmée. Pensez à pré-autoriser la caution depuis l\'application.',
    );
    _notifier(r1, false, 'Caution pré-autorisée ${r1['reference']}', 'Empreinte de 1 000,00 € pour Karim Benali.');
  }

  // ---------------------------------------------------------------- Routage

  Future<http.Response> traiter(http.Request req) async {
    await Future<void>.delayed(const Duration(milliseconds: 150));
    try {
      final multipart = req.headers['content-type']?.startsWith('multipart/') ?? false;
      final corps = multipart ? _fichier(req) : (req.body.isEmpty ? null : jsonDecode(req.body));
      return _json(
        200,
        _router(req.method, req.url.path, req.url.queryParameters, corps, req.headers['Authorization']),
      );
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
        // Comme l'API réelle : le détail complet de chaque réservation du client.
        final ids = _liste(_reservations.values.where((r) => r['clientId'] == clientId)).map((r) => r['id']);
        return [for (final id in ids) _detail(_reservations[id]!)];
      }
      if (m == 'POST' && _eq(p, ['moi', 'reservations'])) return _reserver(clientId, corps as Map);
      if (p.length >= 3 && p[1] == 'reservations') {
        final r = _reservation(int.parse(p[2]));
        if (r['clientId'] != clientId) throw _Erreur(404, 'Réservation introuvable.');
        if (m == 'GET' && p.length == 3) return _detail(r);
        if (m == 'POST' && p.length == 4 && p[3] == 'annulation') return _annuler(r);
        if (m == 'POST' && p.length == 4 && p[3] == 'paiement-en-ligne') return _payerEnLigne(r, null);
        if (m == 'POST' && _eq(p.sublist(3), ['caution', 'preautorisation'])) return _preautoriser(r);
        if (m == 'GET' && p.length == 6 && p[3] == 'pieces') return {'url': null};
      }
      if (m == 'POST' && p.length == 4 && p[1] == 'transactions') return _transactionParId(int.parse(p[2]));
      if (p.length >= 2 && p[1] == 'notifications') return _routeNotifications(m, p.sublist(2), clientId);
      throw _Erreur(404, 'Ressource introuvable.');
    }

    if (compte['role'] != 'GESTIONNAIRE') throw _Erreur(403, 'Accès refusé pour ce compte.');

    if (m == 'GET' && _eq(p, ['tableau-de-bord'])) return _tableauDeBord();
    if (m == 'GET' && _eq(p, ['vehicules'])) return _vehicules.values.toList();
    if (m == 'GET' && p.length == 2 && p[0] == 'vehicules') {
      return _vehicules[int.parse(p[1])] ?? (throw _Erreur(404, 'Véhicule introuvable.'));
    }
    if (p[0] == 'notifications') return _routeNotifications(m, p.sublist(1), null);
    if (m == 'POST' && p.length == 3 && p[0] == 'transactions') return _transactionParId(int.parse(p[1]));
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
          'depart' => _depart(r, corps as Map?),
          'retour' => _retour(r, corps as Map),
          'annulation' => _annuler(r),
          'paiements' => _payer(r, corps as Map),
          'paiement-en-ligne' => _payerEnLigne(r, ((corps as Map?)?['montant'] as num?)?.toDouble()),
          _ => throw _Erreur(404, 'Ressource introuvable.'),
        };
      }
      if (m == 'POST' && _eq(p.sublist(2), ['caution', 'preautorisation'])) return _preautoriser(r);
      if (m == 'POST' && _eq(p.sublist(2), ['caution', 'regularisation'])) {
        return _regulariser(r, ((corps as Map)['retenue'] as num? ?? 0).toDouble());
      }
      if (p.length >= 4 && p[2] == 'etats-des-lieux') return _routeEdl(m, r, p.sublist(3), corps);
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
  bool _occupe(int vehiculeId, DateTime debut, DateTime fin) => _reservations.values.any(
    (r) =>
        r['vehiculeId'] == vehiculeId &&
        (r['statut'] == 'RESERVEE' || r['statut'] == 'EN_COURS') &&
        !DateTime.parse(r['dateDebut'] as String).isAfter(fin) &&
        !DateTime.parse(r['dateFin'] as String).isBefore(debut),
  );

  // ---------------------------------------------------------------- Réservations

  Map<String, dynamic> _creerReservation({
    required int clientId,
    required int vehiculeId,
    required DateTime debut,
    required DateTime fin,
    String? notes,
  }) {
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
      'fraisCarburant': 0.0,
      'etatRetour': null,
      'notes': notes,
      'paiements': <Map<String, dynamic>>[],
      'etatsDesLieux': <Map<String, dynamic>>[],
      'transactions': <Map<String, dynamic>>[],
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
    final r = _creerReservation(
      clientId: clientId,
      vehiculeId: vehiculeId,
      debut: debut,
      fin: fin,
      notes: corps['notes'] as String?,
    );
    _notifier(r, true, 'Réservation confirmée ${r['reference']}', 'Votre réservation ${_periode(r)} est confirmée.');
    _notifier(r, false, 'Nouvelle réservation ${r['reference']}', '${_nomClient(clientId)} a réservé ${_periode(r)}.');
    return _detail(r);
  }

  Map<String, dynamic> _annuler(Map<String, dynamic> r) {
    if (r['statut'] != 'RESERVEE') throw _Erreur(409, 'Seule une réservation non commencée peut être annulée.');
    r['statut'] = 'ANNULEE';
    final caution = _cautionActive(r);
    if (caution != null && caution['statut'] == 'AUTORISEE') caution['statut'] = 'LIBEREE';
    _notifier(r, true, 'Réservation annulée ${r['reference']}', 'Votre réservation est annulée.');
    _notifier(r, false, 'Réservation annulée ${r['reference']}', '${_nomClient(r['clientId'] as int)} a annulé.');
    return _detail(r);
  }

  Map<String, dynamic> _depart(Map<String, dynamic> r, Map? edl) {
    if (r['statut'] != 'RESERVEE') throw _Erreur(409, 'Le départ n\'est possible que pour une réservation à venir.');
    final v = _vehicules[r['vehiculeId']]!;
    if (v['statut'] == 'LOUE') throw _Erreur(409, 'Le véhicule est encore en location.');
    var kmDepart = v['kilometrage'] as int;
    if (edl != null) {
      final km = (edl['kilometrage'] as num).toInt();
      if (km < kmDepart) throw _Erreur(409, 'Le kilométrage relevé ($km) est inférieur au dernier relevé ($kmDepart).');
      kmDepart = km;
      v['kilometrage'] = km;
      _enregistrerEdl(r, 'DEPART', edl);
    }
    r['statut'] = 'EN_COURS';
    r['kmDepart'] = kmDepart;
    r['dateDepart'] = _dateHeure(DateTime.now());
    v['statut'] = 'LOUE';
    _notifier(
      r,
      true,
      'Bonne route ! ${r['reference']}',
      'Votre location a commencé. L\'état des lieux de départ est consultable dans l\'application.',
    );
    return _detail(r);
  }

  void _enregistrerEdl(Map<String, dynamic> r, String moment, Map saisie, {DateTime? realiseLe}) {
    final edls = (r['etatsDesLieux'] as List).cast<Map<String, dynamic>>()..removeWhere((e) => e['moment'] == moment);
    edls.add({
      'id': ++_seqId,
      'moment': moment,
      'kilometrage': saisie['kilometrage'],
      'carburant': saisie['carburant'],
      'proprete': saisie['proprete'],
      'dommages': [
        for (final d in (saisie['dommages'] as List? ?? const []))
          {
            'zone': d['zone'],
            'description': d['description'],
            'gravite': d['gravite'] ?? 'LEGER',
            'nouveau': moment == 'RETOUR' && d['nouveau'] == true,
          },
      ],
      'observations': saisie['observations'],
      'realiseLe': _dateHeure(realiseLe ?? DateTime.now()),
      'realisePar': 'gestionnaire@agence.fr',
      'pv': null,
      'photos': <Map<String, dynamic>>[],
    });
    edls.sort((a, b) => (a['moment'] as String).compareTo(b['moment'] as String));
  }

  dynamic _routeEdl(String m, Map<String, dynamic> r, List<String> p, dynamic corps) {
    if (m == 'GET' && p.length == 3 && p[0] == 'pieces' && p[2] == 'lien') return {'url': null};
    if (m == 'DELETE' && p.length == 2 && p[0] == 'pieces') {
      final id = int.parse(p[1]);
      for (final e in (r['etatsDesLieux'] as List).cast<Map<String, dynamic>>()) {
        if ((e['pv'] as Map?)?['id'] == id) e['pv'] = null;
        (e['photos'] as List).removeWhere((x) => x['id'] == id);
      }
      return null;
    }
    if (m == 'POST' && p.length == 2) {
      final e =
          (r['etatsDesLieux'] as List).cast<Map<String, dynamic>>().where((e) => e['moment'] == p[0]).firstOrNull ??
          (throw _Erreur(409, 'Enregistrez d\'abord l\'état des lieux.'));
      final f = corps as _Fichier;
      final estPdf = f.octets.length > 4 && String.fromCharCodes(f.octets.take(5)) == '%PDF-';
      if (p[1] == 'pv' && !estPdf) throw _Erreur(409, 'Le procès-verbal doit être un fichier PDF.');
      if (p[1] == 'photos' && estPdf) throw _Erreur(409, 'Les photos doivent être au format JPEG, PNG ou WebP.');
      final piece = {
        'id': ++_seqId,
        'type': p[1] == 'pv' ? 'PV_PDF' : 'PHOTO',
        'nom': f.nom,
        'typeContenu': p[1] == 'pv' ? 'application/pdf' : 'image/jpeg',
        'taille': f.octets.length,
        'ajouteLe': _dateHeure(DateTime.now()),
      };
      if (p[1] == 'pv') {
        e['pv'] = piece;
      } else {
        (e['photos'] as List).add(piece);
      }
      return piece;
    }
    throw _Erreur(404, 'Ressource introuvable.');
  }

  /// Extrait le nom et le contenu du champ « fichier » d'une requête multipart.
  static _Fichier _fichier(http.Request req) {
    final brut = latin1.decode(req.bodyBytes);
    final nom = RegExp(r'filename="([^"]*)"').firstMatch(brut)?.group(1) ?? 'fichier';
    final debut = brut.indexOf('\r\n\r\n');
    final limite = '\r\n--${req.headers['content-type']!.split('boundary=').last}';
    final fin = brut.indexOf(limite, debut);
    return _Fichier(
      utf8.decode(latin1.encode(nom), allowMalformed: true),
      req.bodyBytes.sublist(debut < 0 ? 0 : debut + 4, fin < 0 ? req.bodyBytes.length : fin),
    );
  }

  Map<String, dynamic> _retour(Map<String, dynamic> r, Map corps) {
    if (r['statut'] != 'EN_COURS') throw _Erreur(409, 'Le retour n\'est possible que pour une location en cours.');
    final kmRetour = (corps['kmRetour'] as num).toInt();
    final kmDepart = r['kmDepart'] as int;
    if (kmRetour < kmDepart) {
      throw _Erreur(400, 'Données invalides.', {
        'kmRetour': 'Doit être supérieur au kilométrage de départ ($kmDepart km)',
      });
    }
    final dateRetour = DateTime.parse(corps['dateRetour'] as String);
    final debut = DateTime.parse(r['dateDebut'] as String);
    final fin = DateTime.parse(r['dateFin'] as String);
    final tarif = (r['tarifJournalier'] as num).toDouble();
    final joursEffectifs = _jours(debut, dateRetour.isAfter(fin) ? dateRetour : fin);
    final kmParcourus = kmRetour - kmDepart;
    final kmSup = kmParcourus - joursEffectifs * _kmInclusParJour;
    final joursRetard = dateRetour.isAfter(fin) ? dateRetour.difference(fin).inDays : 0;
    var fraisCarburant = 0.0;
    if (corps['carburant'] != null) {
      _enregistrerEdl(r, 'RETOUR', {...corps, 'kilometrage': kmRetour, 'observations': corps['etatRetour']});
      final depart = (r['etatsDesLieux'] as List)
          .cast<Map<String, dynamic>>()
          .where((e) => e['moment'] == 'DEPART')
          .firstOrNull;
      final manque = depart == null ? 0 : (depart['carburant'] as int) - (corps['carburant'] as num).toInt();
      if (manque > 0) fraisCarburant = manque * _prixHuitiemeCarburant;
    }

    r.addAll({
      'statut': 'TERMINEE',
      'kmRetour': kmRetour,
      'dateRetourEffective': _date(dateRetour),
      'kmParcourus': kmParcourus,
      'fraisKilometrage': kmSup > 0 ? kmSup * _prixKmSup : 0.0,
      'fraisRetard': joursRetard * tarif * _majorationRetard,
      'fraisDommages': (corps['fraisDommages'] as num?)?.toDouble() ?? 0.0,
      'fraisCarburant': fraisCarburant,
      'etatRetour': corps['etatRetour'],
    });
    _notifier(
      r,
      true,
      'Location terminée ${r['reference']}',
      'Merci ! Le détail des frais et l\'état des lieux de retour sont dans l\'application.',
    );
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
        .where((p) => p['type'] == 'ACOMPTE' || p['type'] == 'SOLDE' || p['type'] == 'RETENUE_CAUTION')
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
      'retoursAttendus': _liste(
        actives.where((r) => r['statut'] == 'EN_COURS' && !DateTime.parse(r['dateFin'] as String).isAfter(j)),
      ),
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
        .map(
          (r) => {
            'id': r['id'],
            'reference': r['reference'],
            'statut': r['statut'],
            'client': _nomClient(r['clientId'] as int),
            'vehicule': _libelleVehicule(r['vehiculeId'] as int),
            'dateDebut': r['dateDebut'],
            'dateFin': r['dateFin'],
          },
        )
        .toList();
  }

  Map<String, dynamic> _detail(Map<String, dynamic> r) {
    final paiements = (r['paiements'] as List).cast<Map<String, dynamic>>();
    double somme(String type) =>
        paiements.where((p) => p['type'] == type).fold(0.0, (s, p) => s + (p['montant'] as num));
    final reste = _reste(r);
    final caution = _cautionActive(r);
    final preautorisee = caution?['statut'] == 'AUTORISEE' ? (caution!['montant'] as num).toDouble() : 0.0;
    return {
      ...r,
      'client': _nomClient(r['clientId'] as int),
      'vehicule': _libelleVehicule(r['vehiculeId'] as int),
      'montantTotal': _total(r),
      'montantRegle': somme('ACOMPTE') + somme('SOLDE') + somme('RETENUE_CAUTION'),
      'resteAPayer': r['statut'] == 'ANNULEE' ? 0.0 : reste,
      'cautionDetenue': somme('CAUTION') - somme('RESTITUTION_CAUTION'),
      'statutCaution': caution?['statut'],
      'cautionPreautorisee': preautorisee,
      'retenueCautionProposee': r['statut'] == 'TERMINEE' ? (reste < preautorisee ? reste : preautorisee) : 0.0,
    };
  }

  double _total(Map<String, dynamic> r) =>
      ((r['montantPrevu'] as num) +
              (r['fraisRetard'] as num) +
              (r['fraisKilometrage'] as num) +
              (r['fraisDommages'] as num) +
              (r['fraisCarburant'] as num? ?? 0))
          .toDouble();

  double _reste(Map<String, dynamic> r) {
    final regle = (r['paiements'] as List)
        .where((p) => ['ACOMPTE', 'SOLDE', 'RETENUE_CAUTION'].contains(p['type']))
        .fold<double>(0, (s, p) => s + (p['montant'] as num));
    final reste = _total(r) - regle;
    return reste < 0 ? 0 : reste;
  }

  // ---------------------------------------------------------------- Paiement en ligne (simulé : accepté immédiatement)

  Map<String, dynamic>? _cautionActive(Map<String, dynamic> r) => (r['transactions'] as List)
      .cast<Map<String, dynamic>>()
      .where((t) => t['nature'] == 'CAUTION' && t['statut'] != 'ECHOUEE')
      .lastOrNull;

  Map<String, dynamic> _transaction(Map<String, dynamic> r, String nature, double montant) {
    final t = {
      'id': ++_seqId,
      'nature': nature,
      'statut': nature == 'CAUTION' ? 'AUTORISEE' : 'PAYEE',
      'montant': montant,
      'montantCapture': null,
      'prestataire': 'simulation',
      'urlPaiement': null,
      'message': 'Paiement simulé (démo)',
      'creeLe': _dateHeure(DateTime.now()),
      'majLe': _dateHeure(DateTime.now()),
      'reservationId': r['id'],
    };
    (r['transactions'] as List).add(t);
    return t;
  }

  Map<String, dynamic> _payerEnLigne(Map<String, dynamic> r, double? montant) {
    if (r['statut'] == 'ANNULEE') throw _Erreur(409, 'Impossible de payer une réservation annulée.');
    final reste = _reste(r);
    if (reste <= 0) throw _Erreur(409, 'Il n\'y a plus rien à payer sur cette réservation.');
    final aPayer = montant ?? reste;
    if (aPayer > reste) throw _Erreur(409, 'Le montant dépasse le reste à payer.');
    final t = _transaction(r, 'PAIEMENT', aPayer);
    _paiement(r, 'CARTE', aPayer >= reste ? 'SOLDE' : 'ACOMPTE', aPayer, 'Paiement en ligne (démo)');
    _notifier(r, true, 'Paiement reçu ${r['reference']}', 'Nous avons bien reçu votre paiement.');
    _notifier(r, false, 'Paiement reçu ${r['reference']}', '${_nomClient(r['clientId'] as int)} a payé en ligne.');
    return t;
  }

  Map<String, dynamic> _preautoriser(Map<String, dynamic> r) {
    if (r['statut'] != 'RESERVEE' && r['statut'] != 'EN_COURS') {
      throw _Erreur(409, 'La caution se pré-autorise avant ou pendant la location.');
    }
    final auPlusTot = DateTime.parse(r['dateDebut'] as String).subtract(const Duration(days: 1));
    if (_aujourdhui().isBefore(auPlusTot)) {
      throw _Erreur(
        409,
        'La caution pourra être pré-autorisée à partir du ${_date(auPlusTot)} (une empreinte bancaire n\'est valable que quelques jours).',
      );
    }
    if (_cautionActive(r)?['statut'] == 'AUTORISEE') throw _Erreur(409, 'La caution est déjà pré-autorisée.');
    final t = _transaction(r, 'CAUTION', (r['caution'] as num).toDouble());
    _notifier(r, true, 'Caution pré-autorisée ${r['reference']}', 'Le montant est bloqué sur votre carte, pas débité.');
    return t;
  }

  Map<String, dynamic> _regulariser(Map<String, dynamic> r, double retenue) {
    final t = _cautionActive(r);
    if (t == null || t['statut'] != 'AUTORISEE') throw _Erreur(409, 'Aucune caution pré-autorisée à régulariser.');
    if (retenue > 0) {
      if (r['statut'] != 'TERMINEE') throw _Erreur(409, 'Une retenue ne se fait qu\'après le retour du véhicule.');
      if (retenue > (t['montant'] as num)) throw _Erreur(409, 'La retenue dépasse le montant pré-autorisé.');
      if (retenue > _reste(r) + 0.001) throw _Erreur(409, 'La retenue dépasse le reste à payer.');
      t['statut'] = 'CAPTUREE';
      t['montantCapture'] = retenue;
      _paiement(r, 'CARTE', 'RETENUE_CAUTION', retenue, 'Retenue sur l\'empreinte bancaire (démo)');
      _notifier(
        r,
        true,
        'Retenue sur caution ${r['reference']}',
        'Une partie de la caution a été débitée pour couvrir les frais.',
      );
    } else {
      t['statut'] = 'LIBEREE';
      t['montantCapture'] = 0.0;
      _notifier(
        r,
        true,
        'Caution libérée ${r['reference']}',
        'L\'empreinte sur votre carte est levée, rien n\'a été débité.',
      );
    }
    return t;
  }

  Map<String, dynamic> _transactionParId(int id) {
    for (final r in _reservations.values) {
      for (final t in (r['transactions'] as List).cast<Map<String, dynamic>>()) {
        if (t['id'] == id) return t;
      }
    }
    throw _Erreur(404, 'Transaction introuvable.');
  }

  // ---------------------------------------------------------------- Notifications

  void _notifier(Map<String, dynamic> r, bool pourClient, String titre, String message) {
    _notifications.insert(0, {
      'id': ++_seqId,
      'clientId': pourClient ? r['clientId'] : null,
      'titre': titre,
      'message': message,
      'reservationId': r['id'],
      'lue': false,
      'creeLe': _dateHeure(DateTime.now()),
    });
  }

  dynamic _routeNotifications(String m, List<String> p, int? clientId) {
    final miennes = _notifications.where((n) => n['clientId'] == clientId);
    if (m == 'GET' && p.isEmpty) return miennes.toList();
    if (m == 'GET' && _eq(p, ['non-lues'])) return {'nonLues': miennes.where((n) => n['lue'] == false).length};
    if (m == 'POST' && _eq(p, ['lues'])) {
      for (final n in miennes) {
        n['lue'] = true;
      }
      return null;
    }
    if (m == 'POST' && p.length == 2 && p[1] == 'lue') {
      final n =
          miennes.where((n) => n['id'] == int.parse(p[0])).firstOrNull ??
          (throw _Erreur(404, 'Notification introuvable.'));
      n['lue'] = true;
      return null;
    }
    throw _Erreur(404, 'Ressource introuvable.');
  }

  // ---------------------------------------------------------------- Utilitaires

  static bool _eq(List<String> a, List<String> b) =>
      a.length == b.length && List.generate(a.length, (i) => a[i] == b[i]).every((x) => x);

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

  String _periode(Map<String, dynamic> r) =>
      'du ${_date(DateTime.parse(r['dateDebut'] as String))} au ${_date(DateTime.parse(r['dateFin'] as String))}';

  static String _dateHeure(DateTime d) =>
      '${_date(d)}T${d.hour.toString().padLeft(2, '0')}:${d.minute.toString().padLeft(2, '0')}:00';

  static http.Response _json(int statut, Object? corps) => http.Response.bytes(
    utf8.encode(jsonEncode(corps)),
    statut,
    headers: {'content-type': 'application/json; charset=utf-8'},
  );
}

class _Fichier {
  _Fichier(this.nom, this.octets);

  final String nom;
  final List<int> octets;
}

class _Erreur implements Exception {
  _Erreur(this.statut, this.message, [this.erreurs = const {}]);

  final int statut;
  final String message;
  final Map<String, String> erreurs;
}
