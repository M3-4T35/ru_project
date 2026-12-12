import 'package:flutter/foundation.dart';
import 'package:home_widget/home_widget.dart';
import 'package:ru_project/config.dart';
import 'package:ru_project/services/logger.dart';

/// Transmet aux widgets Android de l'écran d'accueil le RU choisi dans l'app.
/// Les widgets récupèrent ensuite eux-mêmes menus et horaires sur l'API,
/// y compris quand l'app est fermée.
class HomeWidgetSync {
  static bool get _supported =>
      !kIsWeb && defaultTargetPlatform == TargetPlatform.android;

  static Future<void> setRestaurant(String restaurantId, String name) async {
    if (!_supported) return;
    try {
      // Toujours le serveur de production : en debug, localhost n'est pas
      // joignable depuis le téléphone.
      await HomeWidget.saveWidgetData<String>(
          'serverUrl', Config.prodServerUrl);
      await HomeWidget.saveWidgetData<String>('restaurantId', restaurantId);
      // « [1 €] Besançon • Resto U' Lumière » -> « Resto U' Lumière »
      await HomeWidget.saveWidgetData<String>(
          'restaurantName', name.split('•').last.trim());
      await HomeWidget.updateWidget(
          qualifiedAndroidName:
              'fr.pleasejustdoit.ru_project.widget.MenuWidgetProvider');
    } catch (e) {
      logger.w('HomeWidgetSync: mise à jour du widget impossible: $e');
    }
  }
}
