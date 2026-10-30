import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:nexomrp_movil/modelos.dart';
import 'package:nexomrp_movil/pantallas/formularios.dart';
import 'package:nexomrp_movil/widgets/comunes.dart';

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

    // "Por atender" incluye el cambio de plan aunque la empresa siga activa, y las suspendidas.
    final suspendida = Empresa.desdeJson({'idEmpresa': 4, 'razonSocial': 'Cuatro', 'estadoSuscripcion': 'SUSPENDIDA'});
    expect(activa.porAtender, isFalse);
    expect(cambio.porAtender, isTrue);
    expect(suspendida.porAtender, isTrue);
  });

  test('los planes se nombran con tilde, como en la web', () {
    expect(etiqueta('BASICO'), 'Básico');
    expect(etiqueta('INTERMEDIO'), 'Intermedio');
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
