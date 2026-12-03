import 'package:flutter_test/flutter_test.dart';
import 'package:location_mobile/modeles/modeles.dart';
import 'package:location_mobile/ui/commun/format.dart';

void main() {
  test('jours facturés : même règle que le serveur', () {
    expect(joursFactures(DateTime(2026, 12, 3), DateTime(2026, 12, 5)), 2);
    expect(joursFactures(DateTime(2026, 12, 3), DateTime(2026, 12, 3)), 1);
  });

  test('lecture d\'une réservation complète renvoyée par l\'API', () {
    final r = Reservation.fromJson({
      'id': 4,
      'reference': 'LOC-2026-00004',
      'statut': 'EN_COURS',
      'clientId': 1,
      'client': 'Marie Martin',
      'vehiculeId': 1,
      'vehicule': 'Renault Clio V',
      'dateDebut': '2026-12-03',
      'dateFin': '2026-12-06',
      'tarifJournalier': 39.00,
      'montantPrevu': 117.00,
      'caution': 800,
      'kmDepart': 23450,
      'dateDepart': '2026-12-03T09:12:00',
      'fraisRetard': 0,
      'montantTotal': 117.0,
      'montantRegle': 50,
      'resteAPayer': 67,
      'cautionDetenue': 800,
      'paiements': [
        {'id': 1, 'montant': 800, 'mode': 'CARTE', 'type': 'CAUTION', 'date': '2026-12-03T09:13:00'},
      ],
    });
    expect(r.statut, StatutReservation.enCours);
    expect(r.jours, 3);
    expect(r.resteAPayer, 67);
    expect(r.paiements.single.type, TypePaiement.caution);
  });

  test('changement de statut d\'un véhicule : le JSON complet est renvoyé', () {
    final v = Vehicule.fromJson({
      'id': 7,
      'immatriculation': 'YZ-901-AB',
      'marque': 'Fiat',
      'modele': 'Ducato',
      'type': 'UTILITAIRE',
      'carburant': 'DIESEL',
      'places': 3,
      'volumeM3': 12.0,
      'kilometrage': 102400,
      'tarifJournalier': 85,
      'caution': 1200,
      'statut': 'MAINTENANCE',
    });
    final json = v.avecStatut(StatutVehicule.disponible);
    expect(json['statut'], 'DISPONIBLE');
    expect(json['immatriculation'], 'YZ-901-AB');
    expect(v.carburant, 'Diesel');
  });

  test('session : aller-retour JSON', () {
    final s = Session(
      jeton: 'abc',
      expireLe: DateTime.utc(2030),
      role: Role.client,
      nom: 'Marie Martin',
      email: 'm@x.fr',
      clientId: 1,
    );
    final relue = Session.fromJson(s.toJson());
    expect(relue.role, Role.client);
    expect(relue.clientId, 1);
    expect(relue.expiree, isFalse);
  });
}
