import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:nexomrp_movil/modulos.dart';
import 'package:nexomrp_movil/servicios/sesion.dart';

/// JWT de prueba (la app no valida la firma; lo hace el servidor).
String token(Map<String, dynamic> carga) {
  String parte(Map<String, dynamic> json) => base64Url.encode(utf8.encode(jsonEncode(json))).replaceAll('=', '');
  return '${parte({'alg': 'HS256'})}.${parte(carga)}.firma';
}

Usuario usuario({
  List<String> roles = const [],
  List<String> permisos = const [],
  List<String> modulos = const [],
  String? nivel,
}) =>
    Usuario.desdeLogin({
      'fullName': 'Prueba',
      'email': 'prueba@empresa.test',
      'roles': roles,
      'modulos': modulos,
      'nivel': ?nivel,
    }, token({'permisos': permisos, 'exp': 4102444800}));

List<String> visibles(Usuario u) => modulosMoviles.where((m) => m.visiblePara(u)).map((m) => m.titulo).toList();

const planCompleto = ['CATALOGO', 'INVENTARIOS', 'DEMANDA_PEDIDOS', 'MOTOR_MRP', 'NOTIFICACIONES'];

void main() {
  test('el almacenero ve solo inventario y artículos', () {
    final u = usuario(
      roles: ['ALMACENERO'],
      permisos: ['INVENTARIO_CREAR', 'INVENTARIO_CONSULTAR', 'ALMACENES_CONSULTAR', 'ARTICULOS_CONSULTAR'],
      modulos: planCompleto,
    );
    expect(visibles(u), ['Movimientos', 'Existencias', 'Artículos']);
  });

  test('el almacenero recibe compras si el plan incluye proveedores', () {
    final u = usuario(
      roles: ['ALMACENERO'],
      permisos: ['INVENTARIO_CREAR', 'INVENTARIO_CONSULTAR', 'ALMACENES_CONSULTAR', 'COMPRAS_RECIBIR'],
      modulos: [...planCompleto, 'PROVEEDORES'],
    );
    expect(visibles(u), ['Movimientos', 'Existencias', 'Recibir compras']);
    expect(visibles(usuario(permisos: ['COMPRAS_RECIBIR'], modulos: planCompleto)), isEmpty);
  });

  test('registrar movimientos exige también consultar almacenes', () {
    final u = usuario(permisos: ['INVENTARIO_CREAR'], modulos: planCompleto);
    expect(visibles(u), isNot(contains('Movimientos')));
  });

  test('el Admin ve lo que incluye el plan de su empresa', () {
    final u = usuario(roles: ['ADMINISTRADOR'], nivel: 'ADMIN', modulos: ['CATALOGO', 'INVENTARIOS']);
    expect(visibles(u), ['Movimientos', 'Existencias', 'Artículos']);
  });

  test('un permiso no alcanza si el plan no incluye el módulo', () {
    final u = usuario(permisos: ['MRP_CONSULTAR', 'PEDIDOS_CONSULTAR'], modulos: ['CATALOGO']);
    expect(visibles(u), isEmpty);
  });

  test('el Super Admin solo ve la consola de plataforma', () {
    final u = usuario(roles: ['SUPER_ADMIN'], nivel: 'SUPER_ADMIN', permisos: ['ARTICULOS_CONSULTAR']);
    expect(visibles(u), ['Empresas', 'Pagos', 'Planes']);
    expect(u.nivelEtiqueta, 'Super Admin');
  });

  test('lee los permisos y el vencimiento del token', () {
    final vigente = token({'permisos': ['MRP_CONSULTAR'], 'exp': 4102444800});
    expect(permisosDelToken(vigente), {'MRP_CONSULTAR'});
    expect(tokenVencido(vigente), isFalse);
    expect(tokenVencido(token({'exp': 1000})), isTrue);
    expect(tokenVencido('no-es-un-token'), isTrue);
    expect(permisosDelToken('no-es-un-token'), isEmpty);
  });
}
