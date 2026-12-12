import 'dart:async';

import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:provider/provider.dart';
import 'package:ru_project/services/ginko_service.dart';

class TransportTimeWidget extends StatefulWidget {
  const TransportTimeWidget({super.key});

  @override
  State<TransportTimeWidget> createState() => _TransportWidgetState();
}

/// Clé de l'arrêt choisi (SharedPreferences), partagée avec l'écran d'accueil.
const String busArretPrefKey = 'bus_arret';

class _TransportWidgetState extends State<TransportTimeWidget> {
  late final GinkoService ginkoService;
  final TextEditingController _arretController = TextEditingController();

  List<String> _arrets = [];
  String _arret = defaultArret;
  Map<String, dynamic>? _horaires;
  bool _loading = true;
  String? _error;
  DateTime? _updatedAt;
  Timer? _timer;

  @override
  void initState() {
    super.initState();
    ginkoService = Provider.of<GinkoService>(context, listen: false);
    _init();
  }

  Future<void> _init() async {
    final prefs = await SharedPreferences.getInstance();
    _arret = prefs.getString(busArretPrefKey) ?? defaultArret;
    _arretController.text = _arret;
    // Liste des arrêts et horaires en parallèle
    final arrets = ginkoService.getArrets();
    await _refresh();
    final list = await arrets;
    if (mounted) setState(() => _arrets = list);
    _timer = Timer.periodic(const Duration(minutes: 1), (_) => _refresh());
  }

  @override
  void dispose() {
    _timer?.cancel();
    _arretController.dispose();
    super.dispose();
  }

  Future<void> _refresh() async {
    if (mounted) setState(() => _loading = true);
    final data = await ginkoService.getHoraires(lieu: _arret);
    if (!mounted) return;
    setState(() {
      _loading = false;
      if (data.isEmpty || data['lignes'] == null) {
        _error = 'Aucun passage trouvé pour « $_arret » pour le moment.';
      } else {
        _error = null;
        _horaires = data;
        _updatedAt = DateTime.now();
      }
    });
  }

  Future<void> _selectArret(String? arret) async {
    FocusManager.instance.primaryFocus?.unfocus(); // ferme le clavier
    if (arret == null || arret == _arret) return;
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString(busArretPrefKey, arret);
    setState(() {
      _arret = arret;
      _horaires = null;
    });
    await _refresh();
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return RefreshIndicator(
      onRefresh: _refresh,
      child: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          LayoutBuilder(
            builder: (context, constraints) => DropdownMenu<String>(
              controller: _arretController,
              width: constraints.maxWidth,
              menuHeight: 360,
              label: const Text('Arrêt de bus / tram'),
              leadingIcon: const Icon(Icons.directions_bus_outlined),
              // Taper quelques lettres filtre la liste des ~700 arrêts
              enableFilter: true,
              // Insensible à la casse et aux accents (« eglise » -> « Église »)
              filterCallback: (entries, filter) {
                final q = foldAccents(filter.trim());
                // Champ non modifié (nom de l'arrêt courant) : liste complète
                if (q.isEmpty || filter == _arret) return entries;
                return entries
                    .where((e) => foldAccents(e.label).contains(q))
                    .toList();
              },
              requestFocusOnTap: true,
              initialSelection: _arret,
              onSelected: _selectArret,
              dropdownMenuEntries: [
                for (final arret in _arrets.isEmpty ? [_arret] : _arrets)
                  DropdownMenuEntry(value: arret, label: arret),
              ],
            ),
          ),
          const SizedBox(height: 8),
          Row(
            children: [
              Expanded(
                child: Text(
                  _updatedAt == null
                      ? ''
                      : 'Mis à jour à ${DateFormat.Hm('fr_FR').format(_updatedAt!)} · actualisation chaque minute',
                  style: theme.textTheme.bodySmall,
                ),
              ),
              IconButton(
                tooltip: 'Actualiser',
                onPressed: _loading ? null : _refresh,
                icon: _loading
                    ? const SizedBox(
                        width: 18,
                        height: 18,
                        child: CircularProgressIndicator(strokeWidth: 2))
                    : const Icon(Icons.refresh),
              ),
            ],
          ),
          const SizedBox(height: 8),
          if (_horaires == null && _loading)
            const Padding(
              padding: EdgeInsets.all(32),
              child: Center(child: CircularProgressIndicator()),
            )
          else if (_error != null && _horaires == null)
            Card(
              child: Padding(
                padding: const EdgeInsets.all(16),
                child: Text(_error!, style: theme.textTheme.bodyMedium),
              ),
            )
          else if (_horaires != null)
            _horairesCard(_horaires!),
        ],
      ),
    );
  }

  Widget _horairesCard(Map<String, dynamic> transportData) {
    return Card(
      elevation: 6,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(15)),
      child: Padding(
        padding: const EdgeInsets.all(16.0),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          mainAxisSize: MainAxisSize.min,
          children: [
            Text(
              transportData['nomExact'] ?? _arret,
              style: TextStyle(
                fontSize: 22,
                fontWeight: FontWeight.bold,
                color: Colors.blue[800],
              ),
            ),
            const SizedBox(height: 16),
            ...Map<String, dynamic>.from(transportData['lignes']).entries.map(
                (line) => _buildLineSection(
                    line.key, Map<String, dynamic>.from(line.value))),
          ],
        ),
      ),
    );
  }
}

/// Minuscules sans accents, pour la recherche d'arrêts.
String foldAccents(String text) {
  const from = 'àâäáãåçéèêëíìîïñóòôöõúùûüýÿœæ';
  const to = 'aaaaaaceeeeiiiinooooouuuuyy';
  final buffer = StringBuffer();
  for (final char in text.toLowerCase().split('')) {
    final i = from.indexOf(char);
    if (char == 'œ') {
      buffer.write('oe');
    } else if (char == 'æ') {
      buffer.write('ae');
    } else {
      buffer.write(i >= 0 && i < to.length ? to[i] : char);
    }
  }
  return buffer.toString();
}

Widget _buildLineSection(String lineNumber, Map<String, dynamic> destinations) {
  return Column(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      Padding(
        padding: const EdgeInsets.symmetric(vertical: 8.0),
        child: Text(
          'Ligne $lineNumber',
          style: TextStyle(
            fontSize: 18,
            fontWeight: FontWeight.w600,
            color: Colors.blue[600],
          ),
        ),
      ),
      ...destinations.entries.map((destinationEntry) {
        return _buildDestinationRow(
            destinationEntry.key, destinationEntry.value);
      }),
      const Divider(height: 16, thickness: 1),
    ],
  );
}

Widget _buildDestinationRow(String destination, List<dynamic> times) {
  return Padding(
    padding: const EdgeInsets.symmetric(vertical: 4.0),
    child: Row(
      children: [
        Expanded(
          child: Text(
            destination,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: const TextStyle(
              fontSize: 16,
              fontWeight: FontWeight.w500,
            ),
          ),
        ),
        const SizedBox(width: 8),
        // Horaires de cette direction : toujours sur UNE ligne.
        Row(
          mainAxisSize: MainAxisSize.min,
          children: times
              .map((time) => Padding(
                    padding: const EdgeInsets.only(left: 8.0),
                    child: Container(
                      padding: const EdgeInsets.symmetric(
                          horizontal: 8, vertical: 4),
                      decoration: BoxDecoration(
                        color: Colors.blue[100],
                        borderRadius: BorderRadius.circular(10),
                      ),
                      child: Text(
                        time,
                        style: TextStyle(
                          color: Colors.blue[800],
                          fontWeight: FontWeight.w600,
                        ),
                      ),
                    ),
                  ))
              .toList(),
        ),
      ],
    ),
  );
}
