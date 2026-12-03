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

  Future<Reservation> depart(int id) async => Reservation.fromJson(await _client.post('/api/reservations/$id/depart'));

  Future<Reservation> retour(
    int id, {
    required int kmRetour,
    required DateTime dateRetour,
    double fraisDommages = 0,
    String? etatRetour,
    bool mettreEnMaintenance = false,
  }) async => Reservation.fromJson(
    await _client.post('/api/reservations/$id/retour', {
      'kmRetour': kmRetour,
      'dateRetour': dateApi(dateRetour),
      'fraisDommages': fraisDommages,
      'etatRetour': etatRetour,
      'mettreEnMaintenance': mettreEnMaintenance,
    }),
  );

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
