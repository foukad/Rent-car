import 'package:intl/intl.dart';

final _euros = NumberFormat.currency(locale: 'fr_FR', symbol: '€');
final _nombre = NumberFormat.decimalPattern('fr_FR');
final _date = DateFormat('dd/MM/yyyy', 'fr_FR');
final _dateCourte = DateFormat('EEE d MMM', 'fr_FR');
final _dateHeure = DateFormat('dd/MM/yyyy HH:mm', 'fr_FR');

String euros(num? v) => v == null ? '—' : _euros.format(v);
String km(num? v) => v == null ? '—' : '${_nombre.format(v)} km';
String date(DateTime? d) => d == null ? '—' : _date.format(d);
String dateCourte(DateTime d) => _dateCourte.format(d);
String dateHeure(DateTime? d) => d == null ? '—' : _dateHeure.format(d.toLocal());
String periode(DateTime debut, DateTime fin) => 'du ${_date.format(debut)} au ${_date.format(fin)}';

/// Jours facturés : même règle que le serveur (du 3 au 5 = 2 jours, minimum 1).
int joursFactures(DateTime debut, DateTime fin) {
  final n = DateTime.utc(
    fin.year,
    fin.month,
    fin.day,
  ).difference(DateTime.utc(debut.year, debut.month, debut.day)).inDays;
  return n < 1 ? 1 : n;
}
