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
  restitutionCaution('RESTITUTION_CAUTION', 'Restitution de caution'),
  retenueCaution('RETENUE_CAUTION', 'Retenue sur caution');

  const TypePaiement(this.code, this.libelle);
  final String code;
  final String libelle;

  /// Types qu'on peut enregistrer à la main (la retenue passe par la régularisation de l'empreinte).
  static const saisissables = [acompte, solde, caution, restitutionCaution];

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
    this.fraisCarburant = 0,
    this.statutCaution,
    this.cautionPreautorisee = 0,
    this.retenueCautionProposee = 0,
    this.etatsDesLieux = const [],
    this.transactions = const [],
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
  final double fraisCarburant;

  /// Statut de la pré-autorisation de caution (empreinte bancaire), ou `null` s'il n'y en a pas.
  final StatutTransaction? statutCaution;
  final double cautionPreautorisee;
  final double retenueCautionProposee;
  final List<EtatDesLieux> etatsDesLieux;
  final List<TransactionEnLigne> transactions;

  EtatDesLieux? etatDesLieux(MomentEdl moment) => etatsDesLieux.where((e) => e.moment == moment).firstOrNull;

  bool get cautionAutorisee => statutCaution == StatutTransaction.autorisee;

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
    fraisCarburant: _num(j['fraisCarburant']),
    statutCaution: j['statutCaution'] == null ? null : StatutTransaction.de(j['statutCaution'] as String),
    cautionPreautorisee: _num(j['cautionPreautorisee']),
    retenueCautionProposee: _num(j['retenueCautionProposee']),
    etatsDesLieux: ((j['etatsDesLieux'] as List?) ?? const [])
        .map((e) => EtatDesLieux.fromJson(e as Map<String, dynamic>))
        .toList(),
    transactions: ((j['transactions'] as List?) ?? const [])
        .map((t) => TransactionEnLigne.fromJson(t as Map<String, dynamic>))
        .toList(),
  );
}

// ---------------------------------------------------------------- États des lieux

enum MomentEdl {
  depart('DEPART', 'Départ'),
  retour('RETOUR', 'Retour');

  const MomentEdl(this.code, this.libelle);
  final String code;
  final String libelle;

  static MomentEdl de(String code) => values.firstWhere((m) => m.code == code);
}

enum Proprete {
  propre('PROPRE', 'Propre'),
  correct('CORRECT', 'Correct'),
  sale('SALE', 'À nettoyer');

  const Proprete(this.code, this.libelle);
  final String code;
  final String libelle;

  static Proprete de(String code) => values.firstWhere((p) => p.code == code);
}

enum Gravite {
  leger('LEGER', 'Léger'),
  moyen('MOYEN', 'Moyen'),
  important('IMPORTANT', 'Important');

  const Gravite(this.code, this.libelle);
  final String code;
  final String libelle;

  static Gravite de(String code) => values.firstWhere((g) => g.code == code);
}

class Dommage {
  Dommage({required this.zone, this.description, this.gravite = Gravite.leger, this.nouveau = false});

  final String zone;
  final String? description;
  final Gravite gravite;

  /// Au retour : absent au départ, donc imputable à la location.
  final bool nouveau;

  String get libelle => [zone, if (description != null && description!.isNotEmpty) description].join(' · ');

  Dommage copie({bool? nouveau}) =>
      Dommage(zone: zone, description: description, gravite: gravite, nouveau: nouveau ?? this.nouveau);

  factory Dommage.fromJson(Map<String, dynamic> j) => Dommage(
    zone: j['zone'] as String,
    description: j['description'] as String?,
    gravite: j['gravite'] == null ? Gravite.leger : Gravite.de(j['gravite'] as String),
    nouveau: j['nouveau'] as bool? ?? false,
  );

  Map<String, dynamic> toJson() => {
    'zone': zone,
    if (description != null && description!.isNotEmpty) 'description': description,
    'gravite': gravite.code,
    'nouveau': nouveau,
  };
}

class PieceJointe {
  PieceJointe({required this.id, required this.estPv, required this.nom, required this.taille});

  final int id;
  final bool estPv;
  final String nom;
  final int taille;

  factory PieceJointe.fromJson(Map<String, dynamic> j) => PieceJointe(
    id: (j['id'] as num).toInt(),
    estPv: j['type'] == 'PV_PDF',
    nom: j['nom'] as String,
    taille: (j['taille'] as num).toInt(),
  );
}

class EtatDesLieux {
  EtatDesLieux({
    required this.moment,
    required this.kilometrage,
    required this.carburant,
    this.proprete,
    this.dommages = const [],
    this.observations,
    this.realiseLe,
    this.realisePar,
    this.pv,
    this.photos = const [],
  });

  final MomentEdl moment;
  final int kilometrage;

  /// Jauge en huitièmes : 0 = vide, 8 = plein.
  final int carburant;
  final Proprete? proprete;
  final List<Dommage> dommages;
  final String? observations;
  final DateTime? realiseLe;
  final String? realisePar;
  final PieceJointe? pv;
  final List<PieceJointe> photos;

  factory EtatDesLieux.fromJson(Map<String, dynamic> j) => EtatDesLieux(
    moment: MomentEdl.de(j['moment'] as String),
    kilometrage: (j['kilometrage'] as num).toInt(),
    carburant: (j['carburant'] as num).toInt(),
    proprete: j['proprete'] == null ? null : Proprete.de(j['proprete'] as String),
    dommages: ((j['dommages'] as List?) ?? const []).map((d) => Dommage.fromJson(d as Map<String, dynamic>)).toList(),
    observations: j['observations'] as String?,
    realiseLe: _date(j['realiseLe']),
    realisePar: j['realisePar'] as String?,
    pv: j['pv'] == null ? null : PieceJointe.fromJson(j['pv'] as Map<String, dynamic>),
    photos: ((j['photos'] as List?) ?? const []).map((p) => PieceJointe.fromJson(p as Map<String, dynamic>)).toList(),
  );
}

/// Saisie d'un état des lieux envoyée au départ (et, pour carburant / propreté / dommages, au retour).
class SaisieEdl {
  SaisieEdl({
    required this.kilometrage,
    required this.carburant,
    this.proprete,
    this.dommages = const [],
    this.observations,
  });

  final int kilometrage;
  final int carburant;
  final Proprete? proprete;
  final List<Dommage> dommages;
  final String? observations;

  Map<String, dynamic> toJson() => {
    'kilometrage': kilometrage,
    'carburant': carburant,
    if (proprete != null) 'proprete': proprete!.code,
    'dommages': dommages.map((d) => d.toJson()).toList(),
    if (observations != null && observations!.isNotEmpty) 'observations': observations,
  };
}

// ---------------------------------------------------------------- Paiement en ligne

enum NatureTransaction {
  paiement('PAIEMENT', 'Paiement en ligne'),
  caution('CAUTION', 'Pré-autorisation de caution');

  const NatureTransaction(this.code, this.libelle);
  final String code;
  final String libelle;

  static NatureTransaction de(String code) => values.firstWhere((n) => n.code == code);
}

enum StatutTransaction {
  enAttente('EN_ATTENTE', 'En attente'),
  payee('PAYEE', 'Payée'),
  autorisee('AUTORISEE', 'Autorisée'),
  capturee('CAPTUREE', 'Retenue'),
  liberee('LIBEREE', 'Libérée'),
  expiree('EXPIREE', 'Expirée'),
  echouee('ECHOUEE', 'Échouée');

  const StatutTransaction(this.code, this.libelle);
  final String code;
  final String libelle;

  static StatutTransaction de(String code) => values.firstWhere((s) => s.code == code);
}

class TransactionEnLigne {
  TransactionEnLigne({
    required this.id,
    required this.nature,
    required this.statut,
    required this.montant,
    this.montantCapture,
    this.urlPaiement,
    this.message,
    this.creeLe,
  });

  final int id;
  final NatureTransaction nature;
  final StatutTransaction statut;
  final double montant;
  final double? montantCapture;

  /// Page de paiement du prestataire à ouvrir ; vide si le paiement est déjà confirmé.
  final String? urlPaiement;
  final String? message;
  final DateTime? creeLe;

  factory TransactionEnLigne.fromJson(Map<String, dynamic> j) => TransactionEnLigne(
    id: (j['id'] as num).toInt(),
    nature: NatureTransaction.de(j['nature'] as String),
    statut: StatutTransaction.de(j['statut'] as String),
    montant: _num(j['montant']),
    montantCapture: _numOuNull(j['montantCapture']),
    urlPaiement: j['urlPaiement'] as String?,
    message: j['message'] as String?,
    creeLe: _date(j['creeLe']),
  );
}

// ---------------------------------------------------------------- Notifications

class NotificationApp {
  NotificationApp({
    required this.id,
    required this.titre,
    required this.message,
    required this.lue,
    required this.creeLe,
    this.reservationId,
  });

  final int id;
  final String titre;
  final String message;
  final bool lue;
  final DateTime creeLe;
  final int? reservationId;

  factory NotificationApp.fromJson(Map<String, dynamic> j) => NotificationApp(
    id: (j['id'] as num).toInt(),
    titre: j['titre'] as String,
    message: j['message'] as String,
    lue: j['lue'] as bool,
    creeLe: DateTime.parse(j['creeLe'] as String),
    reservationId: (j['reservationId'] as num?)?.toInt(),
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
