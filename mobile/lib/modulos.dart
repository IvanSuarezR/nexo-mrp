import 'package:flutter/material.dart';

import 'pantallas/articulos.dart';
import 'pantallas/empresas.dart';
import 'pantallas/inventario.dart';
import 'pantallas/mrp.dart';
import 'pantallas/notificaciones.dart';
import 'pantallas/pedidos.dart';
import 'pantallas/plataforma.dart';
import 'pantallas/preguntar.dart';
import 'pantallas/recepciones.dart';
import 'servicios/sesion.dart';

/// Opción del menú principal. Se muestra solo si el usuario tiene los permisos que exige la API y
/// el plan de su empresa incluye el módulo.
class ModuloMovil {
  const ModuloMovil({
    required this.id,
    required this.titulo,
    required this.descripcion,
    required this.icono,
    required this.pantalla,
    this.permisos = const [],
    this.moduloPlan,
    this.soloSuperAdmin = false,
  });

  /// Identificador con el que la guía de ayuda abre esta pantalla.
  final String id;
  final String titulo;
  final String descripcion;
  final IconData icono;
  final List<String> permisos;
  final String? moduloPlan;
  final bool soloSuperAdmin;
  final Widget Function() pantalla;

  bool visiblePara(Usuario usuario) {
    // El Super Admin administra la plataforma: no entra a los módulos de las empresas.
    if (usuario.esSuperAdmin) return soloSuperAdmin;
    if (soloSuperAdmin) return false;
    if (moduloPlan != null && !usuario.tieneModulo(moduloPlan!)) return false;
    return permisos.every(usuario.tienePermiso);
  }
}

final modulosMoviles = <ModuloMovil>[
  ModuloMovil(
    id: 'movimientos',
    titulo: 'Movimientos',
    descripcion: 'Entradas y salidas escaneando el código',
    icono: Icons.qr_code_scanner,
    permisos: const ['INVENTARIO_CREAR', 'ALMACENES_CONSULTAR'],
    moduloPlan: 'INVENTARIOS',
    pantalla: () => const MovimientoPantalla(),
  ),
  ModuloMovil(
    id: 'existencias',
    titulo: 'Existencias',
    descripcion: 'Saldos por almacén',
    icono: Icons.inventory_2_outlined,
    permisos: const ['INVENTARIO_CONSULTAR'],
    moduloPlan: 'INVENTARIOS',
    pantalla: () => const ExistenciasPantalla(),
  ),
  ModuloMovil(
    id: 'recepciones',
    titulo: 'Recibir compras',
    descripcion: 'Lo que llega de los proveedores, escaneando',
    icono: Icons.local_shipping_outlined,
    permisos: const ['COMPRAS_RECIBIR'],
    moduloPlan: 'PROVEEDORES',
    pantalla: () => const RecepcionesPantalla(),
  ),
  ModuloMovil(
    id: 'articulos',
    titulo: 'Artículos',
    descripcion: 'Buscar o escanear un artículo',
    icono: Icons.category_outlined,
    permisos: const ['ARTICULOS_CONSULTAR'],
    moduloPlan: 'CATALOGO',
    pantalla: () => const ArticulosPantalla(),
  ),
  ModuloMovil(
    id: 'pedidos',
    titulo: 'Pedidos',
    descripcion: 'Pedidos de clientes',
    icono: Icons.receipt_long_outlined,
    permisos: const ['PEDIDOS_CONSULTAR'],
    moduloPlan: 'DEMANDA_PEDIDOS',
    pantalla: () => const PedidosPantalla(),
  ),
  ModuloMovil(
    id: 'mrp',
    titulo: 'Planificación MRP',
    descripcion: 'Corridas y órdenes planificadas',
    icono: Icons.account_tree_outlined,
    permisos: const ['MRP_CONSULTAR'],
    moduloPlan: 'MOTOR_MRP',
    pantalla: () => const MrpPantalla(),
  ),
  ModuloMovil(
    id: 'preguntar',
    titulo: 'Preguntar',
    descripcion: 'Reportes como se los pedirías a tu equipo',
    icono: Icons.forum_outlined,
    permisos: const ['REPORTES_CONSULTAR'],
    moduloPlan: 'REPORTES_IA',
    pantalla: () => const PreguntarPantalla(),
  ),
  ModuloMovil(
    id: 'alertas',
    titulo: 'Alertas',
    descripcion: 'Stock bajo y excepciones',
    icono: Icons.notifications_outlined,
    permisos: const ['NOTIFICACIONES_CONSULTAR'],
    moduloPlan: 'NOTIFICACIONES',
    pantalla: () => const NotificacionesPantalla(),
  ),
  ModuloMovil(
    id: 'empresas',
    titulo: 'Empresas',
    descripcion: 'Clientes, planes y suscripciones',
    icono: Icons.apartment_outlined,
    soloSuperAdmin: true,
    pantalla: () => const EmpresasPantalla(),
  ),
  ModuloMovil(
    id: 'pagos',
    titulo: 'Pagos',
    descripcion: 'Cobros y aprobación de comprobantes',
    icono: Icons.payments_outlined,
    soloSuperAdmin: true,
    pantalla: () => const PagosPantalla(),
  ),
  ModuloMovil(
    id: 'planes',
    titulo: 'Planes',
    descripcion: 'Precios, límites y empresas por plan',
    icono: Icons.workspace_premium_outlined,
    soloSuperAdmin: true,
    pantalla: () => const PlanesPantalla(),
  ),
];
