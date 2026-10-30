import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:nexomrp_movil/main.dart';
import 'package:nexomrp_movil/servicios/sesion.dart';

void main() {
  testWidgets('sin sesión muestra el inicio de sesión, sin elegir servidor, y valida los campos', (tester) async {
    await tester.pumpWidget(NexoMrpApp(sesion: Sesion()));

    expect(find.text('NexoMRP'), findsOneWidget);
    expect(find.text('Servidor'), findsNothing);
    final boton = find.widgetWithText(FilledButton, 'Iniciar sesión');
    expect(boton, findsOneWidget);

    await tester.ensureVisible(boton);
    await tester.tap(boton);
    await tester.pump();

    expect(find.text('Escribe un correo válido'), findsOneWidget);
    expect(find.text('Escribe tu contraseña'), findsOneWidget);
    expect(find.byType(CircularProgressIndicator), findsNothing);
  });

  testWidgets('¿Olvidaste tu contraseña? explica cómo recuperarla', (tester) async {
    await tester.pumpWidget(NexoMrpApp(sesion: Sesion()));
    final enlace = find.text('¿Olvidaste tu contraseña?');
    await tester.ensureVisible(enlace);
    await tester.tap(enlace);
    await tester.pumpAndSettle();
    expect(find.textContaining('enlace de recuperación'), findsOneWidget);
  });
}
