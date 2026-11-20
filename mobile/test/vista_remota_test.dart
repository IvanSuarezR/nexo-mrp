import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:nexomrp_movil/servicios/sesion.dart';
import 'package:nexomrp_movil/widgets/comunes.dart';

void main() {
  testWidgets('recargar muestra los datos nuevos', (tester) async {
    var vuelta = 0;
    final clave = GlobalKey<VistaRemotaState<int>>();
    await tester.pumpWidget(SesionAlcance(
      sesion: Sesion(),
      child: MaterialApp(
        home: Scaffold(
          body: VistaRemota<int>(
            key: clave,
            cargar: (_) async => ++vuelta,
            construir: (context, n) => ListView(children: [Text('Vuelta $n')]),
          ),
        ),
      ),
    ));
    await tester.pumpAndSettle();
    expect(find.text('Vuelta 1'), findsOneWidget);

    await clave.currentState!.recargar();
    await tester.pumpAndSettle();
    expect(find.text('Vuelta 2'), findsOneWidget);
  });
}
