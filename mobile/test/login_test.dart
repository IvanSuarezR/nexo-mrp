import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:nexomrp_movil/main.dart';
import 'package:nexomrp_movil/servicios/api.dart';
import 'package:nexomrp_movil/servicios/sesion.dart';

/// Un servidor que tarda en despertar y al final rechaza la clave.
class _SesionLenta extends Sesion {
  int intentos = 0;

  @override
  Future<void> iniciar(String email, String clave) async {
    intentos++;
    await Future<void>.delayed(const Duration(seconds: 10));
    throw ApiError('Credenciales inválidas', estado: 401);
  }
}

void main() {
  testWidgets('si el servidor tarda, lo avisa y no envía dos veces', (tester) async {
    final sesion = _SesionLenta();
    await tester.pumpWidget(NexoMrpApp(sesion: sesion));
    await tester.enterText(find.widgetWithText(TextFormField, 'Correo'), 'ana@empresa.test');
    await tester.enterText(find.widgetWithText(TextFormField, 'Contraseña'), 'clave');
    final boton = find.widgetWithText(FilledButton, 'Iniciar sesión');
    await tester.ensureVisible(boton);
    await tester.tap(boton);
    await tester.pump();
    await tester.testTextInput.receiveAction(TextInputAction.done);
    await tester.pump(const Duration(seconds: 1));
    expect(find.textContaining('despertando'), findsNothing);

    await tester.pump(const Duration(seconds: 4));
    expect(find.textContaining('despertando'), findsOneWidget);

    await tester.pump(const Duration(seconds: 6));
    expect(find.textContaining('despertando'), findsNothing);
    expect(find.text('Correo o contraseña incorrectos.'), findsOneWidget);
    expect(sesion.intentos, 1);
  });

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
