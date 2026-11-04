import 'dart:io';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:nexomrp_movil/servicios/api.dart';

ApiCliente _cliente(Future<http.Response> Function() respuesta, {required Duration espera}) =>
    ApiCliente(baseUrl: 'https://nube.test', espera: espera, cliente: MockClient((_) => respuesta()));

void main() {
  test('la espera alcanza para despertar el servidor de la nube', () {
    // En producción se vieron esperas de hasta 23 s al arrancar; con 20 s la app decía "No hay conexión".
    expect(ApiCliente.esperaServidor, greaterThanOrEqualTo(const Duration(seconds: 30)));
    expect(ApiCliente(baseUrl: 'https://nube.test').espera, ApiCliente.esperaServidor);
  });

  test('una respuesta lenta dentro de la espera llega bien', () async {
    final api = _cliente(() async {
      await Future<void>.delayed(const Duration(milliseconds: 30));
      return http.Response('{"ok":true}', 200);
    }, espera: const Duration(seconds: 2));
    expect(await api.get('/x'), {'ok': true});
  });

  test('si el servidor no responde a tiempo no culpa a la conexión', () async {
    final api = _cliente(() async {
      await Future<void>.delayed(const Duration(milliseconds: 300));
      return http.Response('{}', 200);
    }, espera: const Duration(milliseconds: 20));
    await expectLater(
      api.get('/x'),
      throwsA(isA<ApiError>().having((e) => e.mensaje, 'mensaje', contains('no respondió a tiempo'))),
    );
    await expectLater(
      api.getBytes('/logo'),
      throwsA(isA<ApiError>().having((e) => e.mensaje, 'mensaje', contains('no respondió a tiempo'))),
    );
  });

  test('sin red dice que no hay conexión', () async {
    final api = _cliente(() async => throw const SocketException('sin red'), espera: const Duration(seconds: 2));
    await expectLater(
      api.get('/x'),
      throwsA(isA<ApiError>().having((e) => e.mensaje, 'mensaje', contains('No hay conexión'))),
    );
  });
}
