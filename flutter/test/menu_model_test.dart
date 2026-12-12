import 'package:flutter_test/flutter_test.dart';
import 'package:ru_project/models/menu.dart';

void main() {
  test('lit tous les repas et sections, dans l\'ordre du CROUS', () {
    final menu = Menu.fromJson({
      'date': '2026-12-14',
      'repas': [
        {
          'nom': 'Déjeuner',
          'sections': [
            {'titre': 'Fromage / dessert', 'plats': 'menu non communiqué'},
            {
              'titre': 'Menu végétarien',
              'plats': ['CURRY POTIRON /POIS']
            },
          ],
        },
        {
          'nom': 'Dîner',
          'sections': [
            {'titre': 'Plats principaux', 'plats': 'menu non communiqué'}
          ],
        },
      ],
    });

    expect(menu.isClosed(), isFalse);
    expect(menu.repas.map((r) => r.nom), ['Déjeuner', 'Dîner']);
    expect(menu.repas[0].sections.map((s) => s.titre),
        ['Fromage / dessert', 'Menu végétarien']);
    expect(menu.repas[0].sections[0].nonCommunique, isTrue);
    expect(menu.repas[0].sections[1].plats, ['CURRY POTIRON /POIS']);
    expect(menu.rienDeCommunique, isFalse);
  });

  test('un jour fermé garde son message', () {
    final menu = Menu.fromJson(
        {'date': '2026-12-21', 'fermeture': 'Structure fermée'});
    expect(menu.isClosed(), isTrue);
    expect(menu.fermeture, 'Structure fermée');
    expect(menu.repas, isEmpty);
  });
}
