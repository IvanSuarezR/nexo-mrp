import 'dart:io';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:nexomrp_movil/guia.dart';
import 'package:nexomrp_movil/pantallas/ayuda.dart';
import 'package:nexomrp_movil/servicios/sesion.dart';

import 'modulos_test.dart' show token, usuario;

const planCompleto = [
  'CATALOGO', 'INVENTARIOS', 'NOTIFICACIONES', 'RESPALDOS', 'DEMANDA_PEDIDOS', 'PROVEEDORES', 'MPS',
  'MOTOR_MRP', 'REPORTES', 'REPORTES_IA',
];

final guia = Guia.desdeJson(File('assets/guia.json').readAsStringSync());

final almacenero = usuario(
  roles: ['ALMACENERO'],
  permisos: ['INVENTARIO_CREAR', 'INVENTARIO_CONSULTAR', 'ALMACENES_CONSULTAR', 'ALMACENES_CREAR', 'ARTICULOS_CONSULTAR'],
  modulos: planCompleto,
);
final admin = usuario(roles: ['ADMINISTRADOR'], nivel: 'ADMIN', modulos: planCompleto);
final superAdmin = usuario(roles: ['SUPER_ADMIN'], nivel: 'SUPER_ADMIN');

List<String> ids(List<TemaGuia> temas) => temas.map((t) => t.id).toList();

void main() {
  test('normaliza mayúsculas, tildes y signos', () {
    expect(normalizar('¿Cómo registro una ENTRADA?'), 'como registro una entrada');
    expect(normalizar('Contraseña olvidada, ¡ayuda!'), 'contrasena olvidada ayuda');
    expect(coinciden('registro', 'registrar'), isTrue);
    expect(coinciden('pedidos', 'pedido'), isTrue);
    expect(coinciden('creo', 'crear'), isTrue);
    expect(coinciden('salida', 'saldo'), isFalse);
    expect(coinciden('mrp', 'mps'), isFalse);
  });

  test('responde con el tema de la tarea aunque se escriba distinto', () {
    expect(guia.buscar('como registro una entrada', almacenero).first.id, 'registrar-movimiento');
    expect(guia.buscar('quiero sacar material del almacen', almacenero).first.id, 'registrar-movimiento');
    expect(guia.buscar('la camara no lee el codigo', almacenero).first.id, 'escanear-codigo');
    expect(guia.buscar('cuánto STOCK hay', almacenero).first.id, 'consultar-existencias');
    expect(guia.buscar('Olvidé mi contraseña', almacenero).first.id, 'cambiar-contrasena');
    expect(guia.buscar('como creo pedidos', admin).first.id, 'registrar-pedido');
    expect(guia.buscar('quiero ejecutar el mrp', admin).first.id, 'ejecutar-mrp');
    expect(guia.buscar('donde veo el kardex', admin).first.id, 'kardex');
    // "Receta" es como se le dice a la estructura de un producto (BOM).
    expect(guia.buscar('como cargo la receta de un producto', admin).first.id, 'crear-bom');
    // Gana el tema que explica más de la pregunta: "logo" pesa más que el verbo "cambiar".
    expect(guia.buscar('como cambio el logo', admin).first.id, 'personalizar');
    expect(guia.buscar('llegó el pedido del proveedor, como lo recibo', admin).first.id, 'recibir-compra');
    expect(guia.buscar('donde pongo el lote de lo que llego', admin).first.id, 'recibir-compra');
    expect(guia.buscar('no me llegan las notificaciones al celular', admin).first.id, 'avisos-telefono');
  });

  test('la bienvenida sugiere tareas del usuario y lo propio del celular', () {
    final sugeridas = guia.sugerencias(almacenero);
    expect(sugeridas.first, '¿Cómo registro una entrada?');
    expect(sugeridas, contains('¿Qué puedo hacer en el celular?'));
    expect(sugeridas, isNot(contains('¿Cómo creo un pedido?')));
  });

  test('una tarea no disponible dice el motivo, como en la web', () {
    expect(textoBloqueo('NIVEL'), 'No disponible para tu nivel');
    expect(textoBloqueo('PERMISO'), 'Tu rol no tiene este permiso');
    expect(textoBloqueo('PLAN'), 'No incluido en tu plan');
  });

  test('sin coincidencias no inventa una respuesta', () {
    expect(guia.buscar('¿Va a llover mañana?', admin), isEmpty);
    expect(guia.buscar('¿?', admin), isEmpty);
  });

  test('el almacenero solo recibe temas de su rol', () {
    final suyos = ids(guia.disponibles(almacenero));
    expect(suyos, containsAll(['registrar-movimiento', 'escanear-codigo', 'consultar-existencias', 'crear-almacen']));
    expect(suyos, isNot(contains('registrar-pedido')));
    expect(suyos, isNot(contains('ejecutar-mrp')));
    expect(suyos, isNot(contains('crear-usuario')));
    expect(suyos, isNot(contains('aprobar-pago')));
    expect(ids(guia.buscar('como creo un pedido', almacenero)), isNot(contains('registrar-pedido')));
  });

  test('un permiso no alcanza si el plan no incluye el módulo', () {
    final planBasico = usuario(
      roles: ['PLANIFICADOR'],
      permisos: ['PEDIDOS_CONSULTAR', 'PEDIDOS_CREAR', 'MRP_CONSULTAR', 'MRP_EJECUTAR', 'REPORTES_CONSULTAR'],
      modulos: ['CATALOGO', 'INVENTARIOS', 'DEMANDA_PEDIDOS'],
    );
    final suyos = ids(guia.disponibles(planBasico));
    expect(suyos, contains('registrar-pedido'));
    expect(suyos, isNot(contains('ejecutar-mrp')));
    expect(suyos, isNot(contains('reportes')));
  });

  test('el Admin ve las tareas de administración y el Super Admin solo las de la plataforma', () {
    expect(ids(guia.disponibles(admin)), containsAll(['crear-usuario', 'crear-rol', 'mejorar-plan', 'bitacora']));
    expect(ids(guia.disponibles(admin)), isNot(contains('aprobar-pago')));

    final plataforma = ids(guia.disponibles(superAdmin));
    expect(plataforma, containsAll(['aprobar-pago', 'suspender-empresa', 'bitacora', 'cerrar-sesion']));
    expect(plataforma, isNot(contains('registrar-movimiento')));
    expect(plataforma, isNot(contains('crear-usuario')));
    // Los temas que hablan del administrador de la empresa no son para el Super Admin.
    expect(plataforma, isNot(contains('no-veo-opcion')));
    expect(guia.sugerencias(superAdmin).first, '¿Cómo apruebo un pago?');
  });

  test('cada tema está completo, abre una pantalla existente y responde sus propias preguntas', () {
    final vistos = <String>{};
    for (final tema in guia.temas) {
      expect(vistos.add(tema.id), isTrue, reason: 'id repetido: ${tema.id}');
      expect(tema.pasos.length, greaterThanOrEqualTo(2), reason: tema.id);
      expect(tema.preguntas, isNotEmpty, reason: tema.id);
      expect(tema.claves.length, greaterThanOrEqualTo(3), reason: tema.id);
      expect(['empresa', 'admin', 'plataforma', 'gestion', 'todos'], contains(tema.alcance), reason: tema.id);
      expect(tema.pasos.join().contains(RegExp(r'HU-|Sprint')), isFalse, reason: tema.id);

      final quien = tema.alcance == 'plataforma' ? superAdmin : admin;
      if (tema.pantalla != null) {
        expect(destinoGuia(tema.pantalla, quien), isNotNull, reason: 'pantalla de ${tema.id}');
      }
      for (final pregunta in tema.preguntas) {
        expect(guia.buscar(pregunta, quien).first.id, tema.id, reason: pregunta);
      }
    }
  });

  testWidgets('la pantalla de ayuda responde con los pasos y el acceso a la pantalla', (tester) async {
    final sesion = Sesion()
      ..token = token({'permisos': <String>[], 'exp': 4102444800})
      ..usuario = almacenero;
    await tester.pumpWidget(SesionAlcance(
      sesion: sesion,
      child: const MaterialApp(home: AyudaPantalla()),
    ));
    await tester.pumpAndSettle();

    expect(find.textContaining('Pregúntame cómo hacer algo'), findsOneWidget);
    expect(find.text('¿Cómo registro una entrada?'), findsOneWidget);

    await tester.enterText(find.byType(TextField), 'como hago una salida');
    await tester.tap(find.byTooltip('Preguntar'));
    await tester.pumpAndSettle();

    expect(find.text('Registrar una entrada, salida o ajuste'), findsOneWidget);
    expect(find.textContaining('Escribe la ', findRichText: true), findsOneWidget);
    expect(find.text('Abrir Movimientos'), findsOneWidget);

    await tester.enterText(find.byType(TextField), 'como creo un usuario');
    await tester.tap(find.byTooltip('Preguntar'));
    await tester.pumpAndSettle();
    expect(find.textContaining('No encontré una respuesta'), findsOneWidget);
  });
}
