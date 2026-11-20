import 'package:flutter_test/flutter_test.dart';
import 'package:nexomrp_movil/modelos.dart';

void main() {
  final orden = OrdenCompra.desdeJson({
    'id': 7,
    'codigo': 'OC-2026-0007',
    'proveedor': 'Maderas del Oriente',
    'estado': 'PARCIAL',
    'fechaEntrega': '2026-11-18',
    'atrasada': true,
    'lineas': [
      {
        'id': 1,
        'articuloId': 10,
        'articuloCodigo': 'MP-PINO-01',
        'articuloDescripcion': 'Tablón de pino',
        'unidad': 'pza',
        'cantidad': 100,
        'cantidadRecibida': 60,
        'cantidadPendiente': 40,
        'controlaLote': false,
      },
      {
        'id': 2,
        'articuloId': 11,
        'articuloCodigo': 'MP-BARNIZ',
        'articuloDescripcion': 'Barniz',
        'unidad': 'lt',
        'cantidad': '12.5',
        'cantidadRecibida': 12.5,
        'cantidadPendiente': 0,
        'controlaLote': true,
      },
    ],
  });

  test('lee la orden por recibir con sus líneas', () {
    expect(orden.codigo, 'OC-2026-0007');
    expect(orden.atrasada, isTrue);
    expect(orden.fechaEntrega, DateTime(2026, 11, 18));
    expect(orden.lineas[1].cantidad, 12.5);
    expect(orden.lineas[1].controlaLote, isTrue);
    expect(orden.pendientes.map((l) => l.codigo), ['MP-PINO-01']);
  });

  test('el código escaneado encuentra la línea pendiente sin importar mayúsculas', () {
    expect(orden.lineaDe(' mp-pino-01 ')?.id, 1);
    expect(orden.lineaDe('MP-BARNIZ'), isNull, reason: 'ya se recibió completa');
    expect(orden.lineaDe('PT-SILLA'), isNull);
  });

  test('un artículo pedido en varias semanas: se escanea primero la línea que se necesita antes', () {
    Map<String, dynamic> linea(int id, String fecha) => {
          'id': id,
          'articuloId': 30,
          'articuloCodigo': 'CP-PAT-003',
          'articuloDescripcion': 'Pata metálica para escritorio',
          'unidad': 'und',
          'cantidad': 100,
          'cantidadRecibida': 0,
          'cantidadPendiente': 100,
          'fechaRequerida': fecha,
        };
    final semanas = OrdenCompra.desdeJson({
      'id': 2,
      'codigo': 'OC-2026-0002',
      'proveedor': 'Metálicas Cotoca S.R.L.',
      'estado': 'APROBADA',
      'lineas': [linea(21, '2026-12-07'), linea(20, '2026-11-23'), linea(22, '2026-11-30')],
    });

    expect(semanas.repetido(semanas.lineas.first), isTrue);
    expect(orden.repetido(orden.lineas.first), isFalse);
    expect(semanas.lineas.first.fechaRequerida, DateTime(2026, 12, 7));
    expect(semanas.lineaDe('cp-pat-003')?.id, 20, reason: 'la del 23/11 se necesita antes');
    expect(semanas.lineaDe('CP-PAT-003', anotadas: {20})?.id, 22, reason: 'la siguiente sin anotar');
    expect(semanas.lineaDe('CP-PAT-003', anotadas: {20, 21, 22})?.id, 20, reason: 'todas anotadas: se corrige la primera');
  });
}
