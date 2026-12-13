import 'package:flutter_test/flutter_test.dart';
import 'package:location_mobile/api/api_client.dart';
import 'package:location_mobile/api/api_exception.dart';
import 'package:location_mobile/api/demo_backend.dart';
import 'package:location_mobile/api/location_api.dart';
import 'package:location_mobile/modeles/modeles.dart';

/// Parcours complet sur le backend simulé de la démo web : état des lieux, PV, caution, paiement, notifications.
void main() {
  late ApiClient http;
  late LocationApi api;

  setUp(() {
    http = ApiClient(http: creerClientDemo(), baseUrl: 'https://demo.local');
    api = LocationApi(http);
  });

  Future<void> connecter(String email, String mdp) async => http.jeton = (await api.connexion(email, mdp)).jeton;

  test('départ avec état des lieux, PV, retour, caution retenue puis notifications du client', () async {
    await connecter('gestionnaire@agence.fr', 'gestion123');
    final aPartir = (await api.tableauDeBord()).departsDuJour.single;

    final caution = await api.preautoriserCaution(aPartir.id, client: false);
    expect(caution.statut, StatutTransaction.autorisee);

    var r = await api.depart(
      aPartir.id,
      SaisieEdl(
        kilometrage: 32200,
        carburant: 8,
        proprete: Proprete.propre,
        dommages: [Dommage(zone: 'Capot')],
      ),
    );
    expect(r.kmDepart, 32200);
    expect(r.etatDesLieux(MomentEdl.depart)!.dommages.single.zone, 'Capot');

    await api.deposerPv(r.id, MomentEdl.depart, '%PDF-1.7 contenu'.codeUnits, 'pv.pdf');
    await expectLater(
      api.deposerPv(r.id, MomentEdl.depart, [0xFF, 0xD8, 0xFF, 0], 'photo.jpg'),
      throwsA(isA<ApiException>()),
    );
    r = await api.reservation(r.id);
    expect(r.etatDesLieux(MomentEdl.depart)!.pv!.nom, 'pv.pdf');

    r = await api.retour(
      r.id,
      kmRetour: 32500,
      dateRetour: r.dateFin,
      fraisDommages: 100,
      carburant: 6,
      dommages: [
        Dommage(zone: 'Capot'),
        Dommage(zone: 'Portière avant droite', nouveau: true),
      ],
    );
    expect(r.fraisCarburant, 30);
    expect(r.etatDesLieux(MomentEdl.retour)!.dommages.where((d) => d.nouveau), hasLength(1));
    expect(r.cautionAutorisee, isTrue);
    expect(r.retenueCautionProposee, r.resteAPayer);

    final regularisee = await api.regulariserCaution(r.id, r.retenueCautionProposee);
    expect(regularisee.statut, StatutTransaction.capturee);
    r = await api.reservation(r.id);
    expect(r.resteAPayer, 0);

    await connecter('marie.martin@example.com', 'client123');
    final titres = (await api.notifications(client: true)).map((n) => n.titre).toList();
    expect(titres, contains(startsWith('Bonne route')));
    expect(titres, contains(startsWith('Retenue sur caution')));
    expect(await api.notificationsNonLues(client: true), greaterThan(0));
    await api.toutMarquerLu(client: true);
    expect(await api.notificationsNonLues(client: true), 0);
  });

  test('le client paie en ligne et la caution ne se pré-autorise pas trop tôt', () async {
    await connecter('marie.martin@example.com', 'client123');
    final reservations = await api.mesReservations();
    // La réservation du Kangoo démarre dans 10 jours.
    final aVenir = reservations.firstWhere(
      (r) => r.dateDebut.isAfter(Calendrier.aujourdhui().add(const Duration(days: 5))),
    );

    await expectLater(api.preautoriserCaution(aVenir.id, client: true), throwsA(isA<ApiException>()));

    final t = await api.payerEnLigne(aVenir.id, client: true);
    expect(t.statut, StatutTransaction.payee);
    expect((await api.maReservation(aVenir.id)).resteAPayer, 0);
  });
}
