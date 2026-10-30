import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:nexomrp_movil/pantallas/ajustes.dart';
import 'package:nexomrp_movil/servicios/sesion.dart';
import 'package:nexomrp_movil/tema.dart';

import 'modulos_test.dart' show usuario;

void main() {
  test('la elección propia manda sobre el modo de la empresa', () {
    const empresaOscura = Apariencia(oscuro: true);
    const empresaClara = Apariencia();
    expect(TemaPropio.empresa.modo(empresaOscura), ThemeMode.dark);
    expect(TemaPropio.empresa.modo(empresaClara), ThemeMode.light);
    expect(TemaPropio.claro.modo(empresaOscura), ThemeMode.light);
    expect(TemaPropio.oscuro.modo(empresaClara), ThemeMode.dark);
    expect(TemaPropio.sistema.modo(empresaClara), ThemeMode.system);
  });

  test('lee el código guardado y usa el de la empresa si no lo reconoce', () {
    expect(TemaPropio.desdeCodigo('OSCURO'), TemaPropio.oscuro);
    expect(TemaPropio.desdeCodigo(null), TemaPropio.empresa);
    expect(TemaPropio.desdeCodigo('AZUL'), TemaPropio.empresa);
  });

  test('toma los colores, el modo y el nombre de la personalización de la empresa', () {
    final apariencia = Apariencia.desdeJson({
      'colorPrimario': '#059669',
      'colorSecundario': '#052E2B',
      'colorAcento': '#F59E0B',
      'modoTema': 'OSCURO',
      'nombreEmpresa': 'Muebles del Sur',
    });
    expect(hexDe(apariencia.colorPrimario), '#059669');
    expect(hexDe(apariencia.colorSecundario), '#052e2b');
    expect(apariencia.oscuro, isTrue);
    expect(apariencia.nombreEmpresa, 'Muebles del Sur');
  });

  testWidgets('ningún texto del tema baja de 12 sp (las insignias usan labelSmall)', (tester) async {
    for (final brillo in Brightness.values) {
      late TextTheme textos;
      await tester.pumpWidget(
        MaterialApp(
          theme: temaDe(const Apariencia(), brillo),
          home: Builder(
            builder: (context) {
              textos = Theme.of(context).textTheme;
              return const SizedBox();
            },
          ),
        ),
      );
      for (final estilo in [textos.labelSmall, textos.labelMedium, textos.bodySmall]) {
        expect(estilo!.fontSize, greaterThanOrEqualTo(12));
      }
    }
  });

  test('la hora y los íconos del teléfono se leen sobre la cabecera, clara u oscura', () {
    expect(estiloBarraSobre(colorNoche).statusBarIconBrightness, Brightness.light);
    expect(estiloBarraSobre(Colors.white).statusBarIconBrightness, Brightness.dark);
  });

  testWidgets('el Super Admin no tiene empresa: su apariencia base es la de la plataforma', (tester) async {
    Future<void> abrirAjustes(Usuario quien) => tester.pumpWidget(
      SesionAlcance(
        sesion: Sesion()..usuario = quien,
        child: const MaterialApp(home: AjustesPantalla()),
      ),
    );

    await abrirAjustes(usuario(nivel: 'SUPER_ADMIN', roles: ['SUPER_ADMIN']));
    expect(find.text('Predeterminado'), findsOneWidget);
    expect(find.text('Como la empresa'), findsNothing);

    await abrirAjustes(usuario(roles: ['ALMACENERO']));
    expect(find.text('Como la empresa'), findsOneWidget);
    expect(find.text('Predeterminado'), findsNothing);
  });
}
