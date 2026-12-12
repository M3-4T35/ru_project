import 'package:flutter_test/flutter_test.dart';
import 'package:ru_project/services/auth_service.dart';

void main() {
  test('401 : message identifiants incorrects sur le champ mot de passe', () {
    final e = loginErrorFrom(401, {
      'error': {'message': 'x', 'field': 'password'}
    })!;
    expect(e['error'], "Nom d'utilisateur ou mot de passe incorrect.");
    expect(e['errorField'], 'password');
  });

  test('429 : trop de tentatives', () {
    expect(loginErrorFrom(429, null)!['error'], contains('Trop de tentatives'));
  });

  test('400 : message et champ du serveur', () {
    final e = loginErrorFrom(400, {
      'error': {'message': 'User already exists', 'field': 'username'}
    })!;
    expect(e['error'], 'User already exists');
    expect(e['errorField'], 'username');
    expect(loginErrorFrom(400, {'error': 'Username is required'})!['error'],
        'Username is required');
  });

  test('erreur inattendue : null', () {
    expect(loginErrorFrom(500, {'error': 'boom'}), isNull);
    expect(loginErrorFrom(null, null), isNull);
  });
}
