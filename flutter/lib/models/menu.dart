const String menuNonCommunique = 'menu non communiqué';

/// Une section du menu telle que publiée par le CROUS (« Grill », « Menu végétarien »...).
class MenuSection {
  final String titre;

  /// Plats de la section ; vide si le CROUS indique « menu non communiqué ».
  final List<String> plats;

  const MenuSection({required this.titre, required this.plats});

  bool get nonCommunique => plats.isEmpty;

  factory MenuSection.fromJson(Map<String, dynamic> json) {
    final raw = json['plats'];
    final plats = raw is List
        ? raw
            .map((e) => e.toString())
            .where((e) => e.isNotEmpty && e != menuNonCommunique)
            .toList()
        : <String>[];
    return MenuSection(titre: json['titre']?.toString() ?? '', plats: plats);
  }

  Map<String, dynamic> toJson() => {
        'titre': titre,
        'plats': plats.isEmpty ? menuNonCommunique : plats,
      };
}

/// Un repas de la journée (« Déjeuner », « Dîner »...) avec ses sections, dans l'ordre du CROUS.
class Repas {
  /// Libellé du repas ; vide si le CROUS ne le précise pas.
  final String nom;
  final List<MenuSection> sections;

  const Repas({required this.nom, required this.sections});

  factory Repas.fromJson(Map<String, dynamic> json) => Repas(
        nom: json['nom']?.toString() ?? '',
        sections: (json['sections'] as List? ?? [])
            .map((s) => MenuSection.fromJson(Map<String, dynamic>.from(s)))
            .toList(),
      );

  Map<String, dynamic> toJson() => {
        'nom': nom,
        'sections': sections.map((s) => s.toJson()).toList(),
      };
}

class Menu {
  final String date;

  /// Message de fermeture ; null si le restaurant est ouvert ce jour-là.
  final String? fermeture;
  final List<Repas> repas;

  Menu({required this.date, this.fermeture, this.repas = const []});

  factory Menu.fromJson(Map<String, dynamic> json) {
    if (json.containsKey('fermeture')) {
      return Menu(date: json['date'], fermeture: json['fermeture']);
    }
    return Menu(
      date: json['date'],
      repas: (json['repas'] as List? ?? [])
          .map((r) => Repas.fromJson(Map<String, dynamic>.from(r)))
          .toList(),
    );
  }

  Map<String, dynamic> toJson() {
    if (fermeture != null) {
      return {'date': date, 'fermeture': fermeture};
    }
    return {'date': date, 'repas': repas.map((r) => r.toJson()).toList()};
  }

  @override
  String toString() => fermeture != null
      ? 'Menu{date: $date, fermeture: $fermeture}'
      : 'Menu{date: $date, repas: ${repas.length}}';

  bool isClosed() => fermeture != null;

  /// Vrai si aucune section du jour n'a de plat publié.
  bool get rienDeCommunique =>
      repas.every((r) => r.sections.every((s) => s.nonCommunique));
}
