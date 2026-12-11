import 'package:flutter/foundation.dart';
import 'package:package_info_plus/package_info_plus.dart';

class Config {
  static final String env = kReleaseMode ? "production" : "development";
  // Surchargeable à la compilation : --dart-define=SERVER_URL=https://...
  static const String _prodServerUrl = String.fromEnvironment(
      'SERVER_URL',
      defaultValue: 'https://ru.mehmetates.fr');

  static final String serverUrl =
      env == "production" ? "$_prodServerUrl/" : "http://localhost:5000";

  static final String apiUrl = env == "production"
      ? "$_prodServerUrl/api"
      : "http://localhost:5000/api";

  static Future<void> init() async {
    PackageInfo packageInfo = await PackageInfo.fromPlatform();
    appVersion = packageInfo.version;
  }

  static String appVersion = '';
}
