import '../modeles/modeles.dart';
import 'api_client.dart';

/// Tous les appels à l'API Spring Boot, regroupés par écran.
class LocationApi {
  LocationApi(this._client);

  final ApiClient _client;

  // ---- Authentification ----

  Future<Session> connexion(String email, String motDePasse) async =>
      Session.fromJson(await _client.post('/api/auth/connexion', {'email': email, 'motDePasse': motDePasse}));

  Future<Session> inscription(Map<String, dynamic> donnees) async =>
      Session.fromJson(await _client.post('/api/auth/inscription', donnees));

  // ---- Catalogue (public et client) ----

  Future<List<Vehicule>> vehiculesDisponibles(DateTime debut, DateTime fin, {TypeVehicule? type}) async {
    final json = await _client.get(
      '/api/vehicules/disponibles',
      params: {'debut': dateApi(debut), 'fin': dateApi(fin), if (type != null) 'type': type.code},
    ) as List;
    return json.map((v) => Vehicule.fromJson(v as Map<String, dynamic>)).toList();
  }

  // ---- Espace client (/api/moi) ----

  Future<ProfilClient> monProfil() async =>
      ProfilClient.fromJson(await _client.get('/api/moi') as Map<String, dynamic>);

  Future<List<Reservation>> mesReservations() async => _reservations(await _client.get('/api/moi/reservations'));

  Future<Reservation> maReservation(int id) async =>
      Reservation.fromJson(await _client.get('/api/moi/reservations/$id'));

  Future<Reservation> reserver(int vehiculeId, DateTime debut, DateTime fin, {String? notes}) async =>
      Reservation.fromJson(
        await _client.post('/api/moi/reservations', {
          'vehiculeId': vehiculeId,
          'dateDebut': dateApi(debut),
          'dateFin': dateApi(fin),
          if (notes != null && notes.isNotEmpty) 'notes': notes,
        }),
      );

  Future<Reservation> annulerMaReservation(int id) async =>
      Reservation.fromJson(await _client.post('/api/moi/reservations/$id/annulation'));

  // ---- Gestionnaire ----

  Future<TableauDeBord> tableauDeBord() async =>
      TableauDeBord.fromJson(await _client.get('/api/tableau-de-bord') as Map<String, dynamic>);

  Future<List<Reservation>> reservations({StatutReservation? statut}) async =>
      _reservations(await _client.get('/api/reservations', params: statut == null ? null : {'statut': statut.code}));

  Future<Reservation> reservation(int id) async => Reservation.fromJson(await _client.get('/api/reservations/$id'));

  Future<Vehicule> vehicule(int id) async => Vehicule.fromJson(await _client.get('/api/vehicules/$id'));

  /// Remise des clés avec l'état des lieux de départ.
  Future<Reservation> depart(int id, SaisieEdl edl) async =>
      Reservation.fromJson(await _client.post('/api/reservations/$id/depart', edl.toJson()));

  /// Retour du véhicule avec l'état des lieux de retour (carburant, propreté, dommages).
  Future<Reservation> retour(
    int id, {
    required int kmRetour,
    required DateTime dateRetour,
    double fraisDommages = 0,
    String? etatRetour,
    bool mettreEnMaintenance = false,
    int? carburant,
    Proprete? proprete,
    List<Dommage> dommages = const [],
  }) async => Reservation.fromJson(
    await _client.post('/api/reservations/$id/retour', {
      'kmRetour': kmRetour,
      'dateRetour': dateApi(dateRetour),
      'fraisDommages': fraisDommages,
      'etatRetour': etatRetour,
      'mettreEnMaintenance': mettreEnMaintenance,
      'carburant': ?carburant,
      if (proprete != null) 'proprete': proprete.code,
      'dommages': dommages.map((d) => d.toJson()).toList(),
    }),
  );

  // ---- États des lieux : PV signé (PDF) et photos ----

  Future<void> deposerPv(int reservationId, MomentEdl moment, List<int> octets, String nom) =>
      _client.envoyerFichier('/api/reservations/$reservationId/etats-des-lieux/${moment.code}/pv', octets, nom);

  Future<void> ajouterPhoto(int reservationId, MomentEdl moment, List<int> octets, String nom) =>
      _client.envoyerFichier('/api/reservations/$reservationId/etats-des-lieux/${moment.code}/photos', octets, nom);

  Future<void> supprimerPiece(int reservationId, int pieceId) =>
      _client.delete('/api/reservations/$reservationId/etats-des-lieux/pieces/$pieceId');

  /// Lien temporaire (10 min) vers un PV ou une photo ; `null` dans la démo hors ligne.
  Future<String?> lienPiece(int reservationId, int pieceId, {required bool client}) async {
    final chemin = client
        ? '/api/moi/reservations/$reservationId/pieces/$pieceId/lien'
        : '/api/reservations/$reservationId/etats-des-lieux/pieces/$pieceId/lien';
    return ((await _client.get(chemin)) as Map<String, dynamic>)['url'] as String?;
  }

  // ---- Paiement en ligne et caution (empreinte bancaire) ----

  Future<TransactionEnLigne> payerEnLigne(int reservationId, {required bool client, double? montant}) async =>
      TransactionEnLigne.fromJson(
        await _client.post(
          client
              ? '/api/moi/reservations/$reservationId/paiement-en-ligne'
              : '/api/reservations/$reservationId/paiement-en-ligne',
          client || montant == null ? null : {'montant': montant},
        ),
      );

  Future<TransactionEnLigne> preautoriserCaution(int reservationId, {required bool client}) async =>
      TransactionEnLigne.fromJson(
        await _client.post(
          client
              ? '/api/moi/reservations/$reservationId/caution/preautorisation'
              : '/api/reservations/$reservationId/caution/preautorisation',
        ),
      );

  /// Débite `retenue` sur l'empreinte (le reste est libéré) ; 0 libère toute la caution.
  Future<TransactionEnLigne> regulariserCaution(int reservationId, double retenue) async => TransactionEnLigne.fromJson(
    await _client.post('/api/reservations/$reservationId/caution/regularisation', {'retenue': retenue}),
  );

  Future<TransactionEnLigne> actualiserTransaction(int transactionId, {required bool client}) async =>
      TransactionEnLigne.fromJson(
        await _client.post(
          client
              ? '/api/moi/transactions/$transactionId/actualisation'
              : '/api/transactions/$transactionId/actualisation',
        ),
      );

  // ---- Notifications ----

  Future<List<NotificationApp>> notifications({required bool client}) async =>
      ((await _client.get(client ? '/api/moi/notifications' : '/api/notifications')) as List)
          .map((n) => NotificationApp.fromJson(n as Map<String, dynamic>))
          .toList();

  Future<int> notificationsNonLues({required bool client}) async =>
      (((await _client.get(client ? '/api/moi/notifications/non-lues' : '/api/notifications/non-lues'))
                  as Map<String, dynamic>)['nonLues']
              as num)
          .toInt();

  Future<void> marquerNotificationLue(int id, {required bool client}) =>
      _client.post(client ? '/api/moi/notifications/$id/lue' : '/api/notifications/$id/lue');

  Future<void> toutMarquerLu({required bool client}) =>
      _client.post(client ? '/api/moi/notifications/lues' : '/api/notifications/lues');

  Future<Reservation> annuler(int id) async =>
      Reservation.fromJson(await _client.post('/api/reservations/$id/annulation'));

  Future<void> payer(
    int id, {
    required double montant,
    required ModePaiement mode,
    required TypePaiement type,
    String? commentaire,
  }) => _client.post('/api/reservations/$id/paiements', {
    'montant': montant,
    'mode': mode.code,
    'type': type.code,
    if (commentaire != null && commentaire.isNotEmpty) 'commentaire': commentaire,
  });

  Future<List<Vehicule>> flotte() async =>
      (await _client.get('/api/vehicules') as List).map((v) => Vehicule.fromJson(v as Map<String, dynamic>)).toList();

  Future<Vehicule> changerStatut(Vehicule v, StatutVehicule statut) async =>
      Vehicule.fromJson(await _client.put('/api/vehicules/${v.id}', v.avecStatut(statut)));

  static List<Reservation> _reservations(dynamic json) =>
      (json as List).map((r) => Reservation.fromJson(r as Map<String, dynamic>)).toList();
}
