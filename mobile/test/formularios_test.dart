import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:nexomrp_movil/modelos.dart';
import 'package:nexomrp_movil/pantallas/formularios.dart';

void main() {
  test('una empresa con una solicitud de cambio de plan tiene un pago por verificar', () {
    final activa = Empresa.desdeJson({'idEmpresa': 1, 'razonSocial': 'Uno', 'estadoSuscripcion': 'ACTIVA'});
    final cambio = Empresa.desdeJson({
      'idEmpresa': 2,
      'razonSocial': 'Dos',
      'estadoSuscripcion': 'ACTIVA',
      'solicitudUpgradePendiente': {'planSolicitadoNombre': 'AVANZADO'},
    });
    final alta = Empresa.desdeJson({'idEmpresa': 3, 'razonSocial': 'Tres', 'estadoSuscripcion': 'PENDIENTE_VERIFICACION'});

    expect(activa.pagoPorVerificar, isFalse);
    expect(cambio.pagoPorVerificar, isTrue);
    expect(cambio.planSolicitado, 'AVANZADO');
    expect(alta.pagoPorVerificar, isTrue);
  });

  testWidgets('el pedido no se puede registrar sin cliente ni artículos', (tester) async {
    await tester.pumpWidget(const MaterialApp(home: NuevoPedidoPantalla()));

    FilledButton registrar() => tester.widget<FilledButton>(find.widgetWithText(FilledButton, 'Registrar pedido'));
    expect(registrar().onPressed, isNull);

    await tester.enterText(find.widgetWithText(TextField, 'Cliente'), 'Muebles del Sur');
    await tester.pump();
    expect(registrar().onPressed, isNull, reason: 'falta al menos un artículo');
    expect(find.text('Agrega al menos un producto terminado: búscalo o escanea su etiqueta.'), findsOneWidget);
  });
}
