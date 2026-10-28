import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:nexomrp_movil/main.dart';
import 'package:nexomrp_movil/servicios/sesion.dart';

void main() {
  testWidgets('sin sesión muestra el inicio de sesión y valida los campos', (tester) async {
    await tester.pumpWidget(NexoMrpApp(sesion: Sesion()));

    expect(find.text('NexoMRP'), findsOneWidget);
    expect(find.text('Iniciar sesión'), findsOneWidget);

    await tester.tap(find.text('Iniciar sesión'));
    await tester.pump();

    expect(find.text('Escribe un correo válido'), findsOneWidget);
    expect(find.text('Escribe tu contraseña'), findsOneWidget);
    expect(find.byType(CircularProgressIndicator), findsNothing);
  });
}
