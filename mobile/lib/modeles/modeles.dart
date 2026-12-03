/// Modèles miroirs des DTO de l'API Spring Boot (`web/api/Dtos.java`).
library;

DateTime? _date(dynamic v) => v == null ? null : DateTime.parse(v as String);
double _num(dynamic v) => v == null ? 0 : (v as num).toDouble();
double? _numOuNull(dynamic v) => v == null ? null : (v as num).toDouble();

/// Format `yyyy-MM-dd` attendu par l'API pour un `LocalDate`.
String dateApi(DateTime d) =>
    '${d.year.toString().padLeft(4, '0')}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';

enum Role { client, gestionnaire }

enum TypeVehicule {
  voiture('VOITURE', 'Voiture'),
  utilitaire('UTILITAIRE', 'Utilitaire');

  const TypeVehicule(this.code, this.libelle);
  final String code;
  final String libelle;

  static TypeVehicule de(String code) => values.firstWhere((t) => t.code == code);
}

enum StatutVehicule {
  disponible('DISPONIBLE', 'Disponible'),
  loue('LOUE', 'Loué'),
  maintenance('MAINTENANCE', 'En maintenance'),
  horsService('HORS_SERVICE', 'Hors service');

  const StatutVehicule(this.code, this.libelle);
  final String code;
  final String libelle;

  static StatutVehicule de(String code) => values.firstWhere((s) => s.code == code);
}

enum StatutReservation {
  reservee('RESERVEE', 'Réservée'),
  enCours('EN_COURS', 'En cours'),
  terminee('TERMINEE', 'Terminée'),
  annulee('ANNULEE', 'Annulée');

  const StatutReservation(this.code, this.libelle);
  final String code;
  final String libelle;

  static StatutReservation de(String code) => values.firstWhere((s) => s.code == code);
}

enum ModePaiement {
  carte('CARTE', 'Carte bancaire'),
  especes('ESPECES', 'Espèces'),
  virement('VIREMENT', 'Virement'),
  cheque('CHEQUE', 'Chèque');

  const ModePaiement(this.code, this.libelle);
  final String code;
  final String libelle;

  static ModePaiement de(String code) => values.firstWhere((m) => m.code == code);
}

enum TypePaiement {
  acompte('ACOMPTE', 'Acompte'),
  solde('SOLDE', 'Solde'),
  caution('CAUTION', 'Dépôt de caution'),
  restitutionCaution('RESTITUTION_CAUTION', 'Restitution de caution');

  const TypePaiement(this.code, this.libelle);
  final String code;
  final String libelle;

  static TypePaiement de(String code) => values.firstWhere((t) => t.code == code);
}

const _carburants = {
  'ESSENCE': 'Essence',
  'DIESEL': 'Diesel',
  'HYBRIDE': 'Hybride',
  'ELECTRIQUE': 'Électrique',
  'GPL': 'GPL',
};

class Session {
  Session({
    required this.jeton,
    required this.expireLe,
    required this.role,
    required this.nom,
    required this.email,
    this.clientId,
  });

  final String jeton;
  final DateTime expireLe;
  final Role role;
  final String nom;
  final String email;
  final int? clientId;

  bool get expiree => DateTime.now().isAfter(expireLe);

  factory Session.fromJson(Map<String, dynamic> j) => Session(
    jeton: j['jeton'] as String,
    expireLe: DateTime.parse(j['expireLe'] as String),
    role: j['role'] == 'GESTIONNAIRE' ? Role.gestionnaire : Role.client,
    nom: j['nom'] as String,
    email: j['email'] as String,
    clientId: (j['clientId'] as num?)?.toInt(),
  );

  Map<String, dynamic> toJson() => {
    'jeton': jeton,
    'expireLe': expireLe.toUtc().toIso8601String(),
    'role': role == Role.gestionnaire ? 'GESTIONNAIRE' : 'CLIENT',
    'nom': nom,
    'email': email,
    'clientId': clientId,
  };
}

class Vehicule {
  Vehicule(this._json);

  /// Le JSON d'origine est conservé pour renvoyer l'objet complet lors d'un PUT.
  final Map<String, dynamic> _json;

  int get id => (_json['id'] as num).toInt();
  String get immatriculation => _json['immatriculation'] as String;
  String get marque => _json['marque'] as String;
  String get modele => _json['modele'] as String;
  String get libelle => '$marque $modele';
  TypeVehicule get type => TypeVehicule.de(_json['type'] as String);
  String get carburant => _carburants[_json['carburant']] ?? _json['carburant'].toString();
  int? get places => (_json['places'] as num?)?.toInt();
  double? get volumeM3 => _numOuNull(_json['volumeM3']);
  int get kilometrage => (_json['kilometrage'] as num).toInt();
  double get tarifJournalier => _num(_json['tarifJournalier']);
  double get caution => _num(_json['caution']);
  StatutVehicule get statut => StatutVehicule.de(_json['statut'] as String);

  Map<String, dynamic> avecStatut(StatutVehicule s) => {..._json, 'statut': s.code};

  factory Vehicule.fromJson(Map<String, dynamic> j) => Vehicule(j);
}

class Paiement {
  Paiement({required this.montant, required this.mode, required this.type, this.date, this.commentaire});

  final double montant;
  final ModePaiement mode;
  final TypePaiement type;
  final DateTime? date;
  final String? commentaire;

  factory Paiement.fromJson(Map<String, dynamic> j) => Paiement(
    montant: _num(j['montant']),
    mode: ModePaiement.de(j['mode'] as String),
    type: TypePaiement.de(j['type'] as String),
    date: _date(j['date']),
    commentaire: j['commentaire'] as String?,
  );
}

/// Résumé (listes) ou détail complet d'une réservation selon l'endpoint.
class Reservation {
  Reservation({
    required this.id,
    required this.reference,
    required this.statut,
    required this.client,
    required this.vehicule,
    required this.dateDebut,
    required this.dateFin,
    this.vehiculeId,
    this.tarifJournalier,
    this.montantPrevu,
    this.caution,
    this.kmDepart,
    this.dateDepart,
    this.kmRetour,
    this.dateRetourEffective,
    this.kmParcourus,
    this.fraisRetard = 0,
    this.fraisKilometrage = 0,
    this.fraisDommages = 0,
    this.montantTotal,
    this.montantRegle,
    this.resteAPayer,
    this.cautionDetenue,
    this.etatRetour,
    this.notes,
    this.paiements = const [],
  });

  final int id;
  final String reference;
  final StatutReservation statut;
  final String client;
  final String vehicule;
  final DateTime dateDebut;
  final DateTime dateFin;
  final int? vehiculeId;
  final double? tarifJournalier;
  final double? montantPrevu;
  final double? caution;
  final int? kmDepart;
  final DateTime? dateDepart;
  final int? kmRetour;
  final DateTime? dateRetourEffective;
  final int? kmParcourus;
  final double fraisRetard;
  final double fraisKilometrage;
  final double fraisDommages;
  final double? montantTotal;
  final double? montantRegle;
  final double? resteAPayer;
  final double? cautionDetenue;
  final String? etatRetour;
  final String? notes;
  final List<Paiement> paiements;

  int get jours {
    final n = dateFin.difference(dateDebut).inDays;
    return n < 1 ? 1 : n;
  }

  bool get enRetard {
    final aujourdhui = Calendrier.aujourdhui();
    return statut == StatutReservation.enCours && aujourdhui.isAfter(dateFin);
  }

  factory Reservation.fromJson(Map<String, dynamic> j) => Reservation(
    id: (j['id'] as num).toInt(),
    reference: j['reference'] as String,
    statut: StatutReservation.de(j['statut'] as String),
    client: j['client'] as String,
    vehicule: j['vehicule'] as String,
    dateDebut: DateTime.parse(j['dateDebut'] as String),
    dateFin: DateTime.parse(j['dateFin'] as String),
    vehiculeId: (j['vehiculeId'] as num?)?.toInt(),
    tarifJournalier: _numOuNull(j['tarifJournalier']),
    montantPrevu: _numOuNull(j['montantPrevu']),
    caution: _numOuNull(j['caution']),
    kmDepart: (j['kmDepart'] as num?)?.toInt(),
    dateDepart: _date(j['dateDepart']),
    kmRetour: (j['kmRetour'] as num?)?.toInt(),
    dateRetourEffective: _date(j['dateRetourEffective']),
    kmParcourus: (j['kmParcourus'] as num?)?.toInt(),
    fraisRetard: _num(j['fraisRetard']),
    fraisKilometrage: _num(j['fraisKilometrage']),
    fraisDommages: _num(j['fraisDommages']),
    montantTotal: _numOuNull(j['montantTotal']),
    montantRegle: _numOuNull(j['montantRegle']),
    resteAPayer: _numOuNull(j['resteAPayer']),
    cautionDetenue: _numOuNull(j['cautionDetenue']),
    etatRetour: j['etatRetour'] as String?,
    notes: j['notes'] as String?,
    paiements: ((j['paiements'] as List?) ?? const [])
        .map((p) => Paiement.fromJson(p as Map<String, dynamic>))
        .toList(),
  );
}

class TableauDeBord {
  TableauDeBord({
    required this.vehiculesTotal,
    required this.vehiculesDisponibles,
    required this.vehiculesLoues,
    required this.vehiculesMaintenance,
    required this.locationsEnCours,
    required this.reservationsAVenir,
    required this.chiffreAffairesMois,
    required this.tauxOccupation,
    required this.departsDuJour,
    required this.retoursAttendus,
  });

  final int vehiculesTotal;
  final int vehiculesDisponibles;
  final int vehiculesLoues;
  final int vehiculesMaintenance;
  final int locationsEnCours;
  final int reservationsAVenir;
  final double chiffreAffairesMois;
  final int tauxOccupation;
  final List<Reservation> departsDuJour;
  final List<Reservation> retoursAttendus;

  factory TableauDeBord.fromJson(Map<String, dynamic> j) {
    List<Reservation> liste(String cle) =>
        (j[cle] as List).map((r) => Reservation.fromJson(r as Map<String, dynamic>)).toList();
    return TableauDeBord(
      vehiculesTotal: (j['vehiculesTotal'] as num).toInt(),
      vehiculesDisponibles: (j['vehiculesDisponibles'] as num).toInt(),
      vehiculesLoues: (j['vehiculesLoues'] as num).toInt(),
      vehiculesMaintenance: (j['vehiculesMaintenance'] as num).toInt(),
      locationsEnCours: (j['locationsEnCours'] as num).toInt(),
      reservationsAVenir: (j['reservationsAVenir'] as num).toInt(),
      chiffreAffairesMois: _num(j['chiffreAffairesMois']),
      tauxOccupation: (j['tauxOccupation'] as num).toInt(),
      departsDuJour: liste('departsDuJour'),
      retoursAttendus: liste('retoursAttendus'),
    );
  }
}

class ProfilClient {
  ProfilClient({
    required this.nom,
    required this.prenom,
    required this.email,
    required this.telephone,
    required this.numeroPermis,
    required this.datePermis,
    this.adresse,
  });

  final String nom;
  final String prenom;
  final String email;
  final String telephone;
  final String numeroPermis;
  final DateTime datePermis;
  final String? adresse;

  factory ProfilClient.fromJson(Map<String, dynamic> j) => ProfilClient(
    nom: j['nom'] as String,
    prenom: j['prenom'] as String,
    email: j['email'] as String,
    telephone: j['telephone'] as String,
    numeroPermis: j['numeroPermis'] as String,
    datePermis: DateTime.parse(j['datePermis'] as String),
    adresse: j['adresse'] as String?,
  );
}

abstract final class Calendrier {
  static DateTime aujourdhui() {
    final n = DateTime.now();
    return DateTime(n.year, n.month, n.day);
  }
}
