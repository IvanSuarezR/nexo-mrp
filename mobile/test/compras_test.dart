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
}
