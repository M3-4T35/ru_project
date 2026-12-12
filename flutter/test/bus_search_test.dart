import 'package:flutter_test/flutter_test.dart';
import 'package:ru_project/widgets/bus_widget.dart';

void main() {
  test('foldAccents ignore casse et accents', () {
    expect(foldAccents('Église Saint-Ferjeux'), 'eglise saint-ferjeux');
    expect(foldAccents('Crous Université'), 'crous universite');
    expect(foldAccents('Cœur'), 'coeur');
    expect(foldAccents('Brulard'), 'brulard');
  });
}
