import 'dart:io';

import 'package:flutter_test/flutter_test.dart';

/// El asistente del servidor responde a la app con los mismos temas que trae la guía local: si se
/// edita uno, hay que copiar el otro (mobile/assets/guia.json → backend/.../ayuda/movil.json).
void main() {
  test('la guía de la app y la copia del servidor son iguales', () {
    final local = File('assets/guia.json').readAsStringSync().replaceAll('\r\n', '\n');
    final servidor = File('../backend/src/main/resources/ayuda/movil.json').readAsStringSync().replaceAll('\r\n', '\n');
    expect(servidor, local);
  });
}
