import 'package:dio/dio.dart';
import 'package:ru_project/services/logger.dart';

/// Arrêt affiché par défaut (le plus proche du RU Lumière).
const String defaultArret = 'Crous Université';

class GinkoService {
  final Dio _dio;

  GinkoService({required Dio dio}) : _dio = dio;

  /// Prochains passages à un arrêt : { nomExact, lignes: { ligne: { destination: [temps] } } }.
  Future<Map<String, dynamic>> getHoraires({String lieu = defaultArret}) async {
    try {
      final Response response =
          await _dio.get('/ginko/info', queryParameters: {'lieu': lieu});
      if (response.statusCode == 200) {
        return Map<String, dynamic>.from(response.data);
      }
      logger.e('Invalid response from server: ${response.statusCode}');
      return {};
    } catch (e) {
      logger.e('Failed to get bus schedules: $e');
      return {};
    }
  }

  /// Noms de tous les arrêts Ginko de Besançon, triés.
  Future<List<String>> getArrets() async {
    try {
      final Response response = await _dio.get('/ginko/arrets');
      if (response.statusCode == 200) {
        return List<String>.from(response.data['arrets'] ?? []);
      }
      logger.e('Invalid response from server: ${response.statusCode}');
      return [];
    } catch (e) {
      logger.e('Failed to get bus stops: $e');
      return [];
    }
  }
}
