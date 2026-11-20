import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../modelos.dart';
import '../modulos.dart';
import '../servicios/api.dart';
import '../servicios/sesion.dart';
import '../tema.dart';
import '../widgets/comunes.dart';
import 'ajustes.dart';
import 'ayuda.dart';
import 'empresas.dart';
import 'inventario.dart';
import 'mrp.dart';
import 'notificaciones.dart';
import 'pedidos.dart';

/// Pantalla principal con la barra de navegación inferior: Inicio, Ayuda y Ajustes.
class InicioPantalla extends StatefulWidget {
  const InicioPantalla({super.key});

  @override
  State<InicioPantalla> createState() => _InicioPantallaState();
}

class _InicioPantallaState extends State<InicioPantalla> {
  int _pestana = 0;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      // Las pestañas conservan su estado (la conversación de Ayuda, por ejemplo).
      body: IndexedStack(
        index: _pestana,
        children: [
          _Tablero(alPedirAyuda: () => setState(() => _pestana = 1)),
          const AyudaPantalla(enPestana: true),
          const AjustesPantalla(),
        ],
      ),
      bottomNavigationBar: NavigationBar(
        selectedIndex: _pestana,
        onDestinationSelected: (indice) => setState(() => _pestana = indice),
        destinations: const [
          NavigationDestination(icon: Icon(Icons.home_outlined), selectedIcon: Icon(Icons.home), label: 'Inicio'),
          NavigationDestination(
            icon: Icon(Icons.support_agent_outlined),
            selectedIcon: Icon(Icons.support_agent),
            label: 'Ayuda',
          ),
          NavigationDestination(
            icon: Icon(Icons.settings_outlined),
            selectedIcon: Icon(Icons.settings),
            label: 'Ajustes',
          ),
        ],
      ),
    );
  }
}

/// Cifras del inicio. Cada una se pide solo si el rol y el plan la permiten; las que fallan quedan
/// en null y no se muestran.
class ResumenInicio {
  int? alertas;
  double? stock;
  int? articulosConStock;
  int? pedidosActivos;
  int? ordenesMrp;
  int? empresas;
  int? empresasActivas;
  int? pagosPorVerificar;
}

Future<ResumenInicio> cargarResumen(ApiCliente api, Usuario usuario) async {
  final resumen = ResumenInicio();
  Future<void> intentar(Future<void> Function() tarea) async {
    try {
      await tarea();
    } on ApiError catch (e) {
      if (e.sinSesion) rethrow;
    } catch (_) {}
  }

  if (usuario.esSuperAdmin) {
    await intentar(() async {
      final empresas = (await api.get('/api/saas/superadmin/tenants') as List)
          .map((e) => Empresa.desdeJson(e as Map<String, dynamic>))
          .toList();
      resumen.empresas = empresas.length;
      resumen.empresasActivas = empresas.where((e) => e.estado == 'ACTIVA').length;
      resumen.pagosPorVerificar = empresas.where((e) => e.pagoPorVerificar).length;
    });
    return resumen;
  }
  await Future.wait([
    if (usuario.tieneModulo('NOTIFICACIONES') && usuario.tienePermiso('NOTIFICACIONES_CONSULTAR'))
      intentar(() async {
        final datos = await api.get('/api/notificaciones/resumen') as Map<String, dynamic>;
        resumen.alertas = (datos['noLeidas'] as num?)?.toInt();
      }),
    if (usuario.tieneModulo('INVENTARIOS') && usuario.tienePermiso('INVENTARIO_CONSULTAR'))
      intentar(() async {
        final saldos = (await api.get('/api/saldos') as List)
            .map((s) => Saldo.desdeJson(s as Map<String, dynamic>))
            .toList();
        resumen.stock = saldos.fold<double>(0, (total, s) => total + s.cantidad);
        resumen.articulosConStock = saldos.where((s) => s.cantidad > 0).map((s) => s.idArticulo).toSet().length;
      }),
    if (usuario.tieneModulo('DEMANDA_PEDIDOS') && usuario.tienePermiso('PEDIDOS_CONSULTAR'))
      intentar(() async {
        final pedidos = (await api.get('/api/pedidos-clientes') as List).map(
          (p) => Pedido.desdeJson(p as Map<String, dynamic>),
        );
        resumen.pedidosActivos = pedidos.where((p) => p.estado == 'CONFIRMADO' || p.estado == 'EN_PRODUCCION').length;
      }),
    if (usuario.tieneModulo('MOTOR_MRP') && usuario.tienePermiso('MRP_CONSULTAR'))
      intentar(() async {
        final corridas = (await api.get('/api/mrp/corridas') as List)
            .map((c) => CorridaMrp.desdeJson(c as Map<String, dynamic>))
            .toList();
        if (corridas.isNotEmpty) resumen.ordenesMrp = corridas.first.ordenes;
      }),
  ]);
  return resumen;
}

class _Tablero extends StatefulWidget {
  const _Tablero({required this.alPedirAyuda});

  final VoidCallback alPedirAyuda;

  @override
  State<_Tablero> createState() => _TableroState();
}

class _TableroState extends State<_Tablero> {
  ResumenInicio? _resumen;
  bool _cargando = true;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => _recargar());
  }

  Future<void> _recargar() async {
    final sesion = SesionAlcance.leer(context);
    final usuario = sesion.usuario;
    if (usuario == null) return;
    setState(() => _cargando = true);
    try {
      final resumen = await cargarResumen(sesion.api, usuario);
      if (mounted) setState(() => _resumen = resumen);
    } on ApiError catch (e) {
      if (e.sinSesion) await sesion.cerrar();
    } finally {
      if (mounted) setState(() => _cargando = false);
    }
    // La personalización de la empresa pudo cambiar en la web.
    sesion.actualizarApariencia();
  }

  void _abrir(Widget Function() pantalla) =>
      Navigator.of(context).push(MaterialPageRoute<void>(builder: (_) => pantalla())).then((_) => _recargar());

  @override
  Widget build(BuildContext context) {
    final sesion = SesionAlcance.de(context);
    final usuario = sesion.usuario!;
    final tema = Theme.of(context);
    final esquema = tema.colorScheme;
    final modulos = modulosMoviles.where((m) => m.visiblePara(usuario)).toList();
    final movimientos = modulos.where((m) => m.id == 'movimientos').firstOrNull;
    final verAlertas = !usuario.esSuperAdmin && modulos.any((m) => m.id == 'alertas');
    final resumen = _resumen;
    // El botón principal usa el color de la empresa en claro y en oscuro, como los botones de la web.
    final marca = sesion.apariencia.colorPrimario;
    final sobreMarca = ThemeData.estimateBrightnessForColor(marca) == Brightness.dark ? Colors.white : Colors.black;

    final contenido = RefreshIndicator(
      onRefresh: _recargar,
      child: CustomScrollView(
        physics: const AlwaysScrollableScrollPhysics(),
        slivers: [
          SliverToBoxAdapter(
            child: _Cabecera(
              apariencia: sesion.apariencia,
              usuario: usuario,
              alertas: verAlertas ? resumen?.alertas : null,
              alAbrirAlertas: verAlertas ? () => _abrir(() => const NotificacionesPantalla()) : null,
            ),
          ),
          SliverPadding(
            padding: const EdgeInsets.fromLTRB(16, 20, 16, 8),
            sliver: SliverToBoxAdapter(
              child: Row(
                children: [
                  Text('Resumen', style: tema.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w700)),
                  const Spacer(),
                  if (_cargando) const SizedBox.square(dimension: 16, child: CircularProgressIndicator(strokeWidth: 2)),
                ],
              ),
            ),
          ),
          SliverPadding(
            padding: const EdgeInsets.symmetric(horizontal: 16),
            sliver: SliverGrid(
              gridDelegate: SliverGridDelegateWithMaxCrossAxisExtent(
                maxCrossAxisExtent: 240,
                mainAxisExtent: MediaQuery.textScalerOf(context).scale(112),
                mainAxisSpacing: 12,
                crossAxisSpacing: 12,
              ),
              delegate: SliverChildListDelegate([for (final cifra in _cifras(usuario, resumen, modulos)) cifra]),
            ),
          ),
          if (movimientos != null)
            SliverPadding(
              padding: const EdgeInsets.fromLTRB(16, 16, 16, 0),
              sliver: SliverToBoxAdapter(
                child: Material(
                  color: marca,
                  borderRadius: BorderRadius.circular(16),
                  child: InkWell(
                    borderRadius: BorderRadius.circular(16),
                    onTap: () => _abrir(movimientos.pantalla),
                    child: Padding(
                      padding: const EdgeInsets.all(16),
                      child: Row(
                        children: [
                          Container(
                            padding: const EdgeInsets.all(10),
                            decoration: BoxDecoration(
                              color: sobreMarca.withValues(alpha: 0.15),
                              borderRadius: BorderRadius.circular(12),
                            ),
                            child: Icon(Icons.qr_code_scanner, color: sobreMarca, size: 28),
                          ),
                          const SizedBox(width: 14),
                          Expanded(
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text(
                                  'Escanear y registrar',
                                  style: TextStyle(color: sobreMarca, fontSize: 16, fontWeight: FontWeight.w800),
                                ),
                                Text(
                                  'Entradas, salidas y ajustes con la cámara',
                                  style: TextStyle(color: sobreMarca.withValues(alpha: 0.85), fontSize: 13),
                                ),
                              ],
                            ),
                          ),
                          Icon(Icons.arrow_forward, color: sobreMarca),
                        ],
                      ),
                    ),
                  ),
                ),
              ),
            ),
          SliverPadding(
            padding: const EdgeInsets.fromLTRB(16, 22, 16, 8),
            sliver: SliverToBoxAdapter(
              child: Text(
                usuario.esSuperAdmin ? 'Plataforma' : 'Tus módulos',
                style: tema.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w700),
              ),
            ),
          ),
          if (modulos.isEmpty)
            SliverToBoxAdapter(
              child: Padding(
                padding: const EdgeInsets.all(24),
                child: Text(
                  'Tu rol no tiene opciones disponibles en la app. Pide al administrador de tu empresa los '
                  'permisos que necesitas.',
                  textAlign: TextAlign.center,
                  style: TextStyle(color: esquema.onSurfaceVariant),
                ),
              ),
            )
          else
            SliverPadding(
              padding: const EdgeInsets.symmetric(horizontal: 16),
              sliver: SliverGrid(
                gridDelegate: SliverGridDelegateWithMaxCrossAxisExtent(
                  maxCrossAxisExtent: 220,
                  // Con la descripción en dos líneas la tarjeta mide 144.
                  mainAxisExtent: MediaQuery.textScalerOf(context).scale(144),
                  mainAxisSpacing: 12,
                  crossAxisSpacing: 12,
                ),
                delegate: SliverChildListDelegate([
                  for (final modulo in modulos) _TarjetaModulo(modulo: modulo, alAbrir: () => _abrir(modulo.pantalla)),
                ]),
              ),
            ),
          SliverPadding(
            padding: const EdgeInsets.fromLTRB(16, 16, 16, 24),
            sliver: SliverToBoxAdapter(
              child: Card(
                clipBehavior: Clip.antiAlias,
                child: ListTile(
                  leading: CircleAvatar(
                    backgroundColor: esquema.primaryContainer,
                    foregroundColor: esquema.onPrimaryContainer,
                    child: const Icon(Icons.support_agent),
                  ),
                  title: const Text('¿Dudas? Pregúntale al asistente'),
                  subtitle: const Text('Te da los pasos del manual según tu rol'),
                  trailing: const Icon(Icons.chevron_right),
                  onTap: widget.alPedirAyuda,
                ),
              ),
            ),
          ),
        ],
      ),
    );

    // La franja de la barra de estado queda fija con el color de la cabecera: así la hora y los
    // íconos del teléfono se leen aunque el contenido se desplace por debajo.
    final fondoCabecera = _fondoCabecera(sesion.apariencia, usuario);
    return AnnotatedRegion<SystemUiOverlayStyle>(
      value: estiloBarraSobre(fondoCabecera),
      child: Column(
        children: [
          Container(color: fondoCabecera, height: MediaQuery.paddingOf(context).top),
          Expanded(
            child: MediaQuery.removePadding(context: context, removeTop: true, child: contenido),
          ),
        ],
      ),
    );
  }

  List<Widget> _cifras(Usuario usuario, ResumenInicio? resumen, List<ModuloMovil> modulos) {
    bool tiene(String id) => modulos.any((m) => m.id == id);
    if (usuario.esSuperAdmin) {
      return [
        _Cifra(
          icono: Icons.apartment_outlined,
          titulo: 'Empresas',
          valor: resumen?.empresas?.toString(),
          alTocar: () => _abrir(() => const EmpresasPantalla()),
        ),
        _Cifra(
          icono: Icons.verified_outlined,
          titulo: 'Activas',
          valor: resumen?.empresasActivas?.toString(),
          alTocar: () => _abrir(() => const EmpresasPantalla()),
        ),
        _Cifra(
          icono: Icons.pending_actions_outlined,
          titulo: 'Pagos por verificar',
          valor: resumen?.pagosPorVerificar?.toString(),
          destacada: (resumen?.pagosPorVerificar ?? 0) > 0,
          alTocar: () => _abrir(() => const EmpresasPantalla()),
        ),
      ];
    }
    return [
      if (tiene('existencias'))
        _Cifra(
          icono: Icons.inventory_2_outlined,
          titulo: 'Stock disponible',
          valor: resumen?.stock == null ? null : formatoTotal(resumen!.stock!),
          detalle: resumen?.articulosConStock == null ? null : contar(resumen!.articulosConStock!, 'artículo'),
          alTocar: () => _abrir(() => const ExistenciasPantalla()),
        ),
      if (tiene('alertas'))
        _Cifra(
          icono: Icons.notifications_outlined,
          titulo: 'Alertas sin leer',
          valor: resumen?.alertas?.toString(),
          destacada: (resumen?.alertas ?? 0) > 0,
          alTocar: () => _abrir(() => const NotificacionesPantalla()),
        ),
      if (tiene('pedidos'))
        _Cifra(
          icono: Icons.receipt_long_outlined,
          titulo: 'Pedidos activos',
          valor: resumen?.pedidosActivos?.toString(),
          alTocar: () => _abrir(() => const PedidosPantalla()),
        ),
      if (tiene('mrp'))
        _Cifra(
          icono: Icons.account_tree_outlined,
          titulo: 'Órdenes MRP',
          valor: resumen?.ordenesMrp?.toString() ?? (resumen == null ? null : '—'),
          detalle: resumen?.ordenesMrp == null ? null : 'del último cálculo',
          alTocar: () => _abrir(() => const MrpPantalla()),
        ),
    ];
  }
}

/// Color de la cabecera: el del menú de la empresa; el Super Admin usa el azul noche de la plataforma.
Color _fondoCabecera(Apariencia apariencia, Usuario usuario) =>
    usuario.esSuperAdmin ? colorNoche : apariencia.colorSecundario;

/// Cabecera con el color, el logo y el nombre de la empresa.
class _Cabecera extends StatelessWidget {
  const _Cabecera({required this.apariencia, required this.usuario, this.alertas, this.alAbrirAlertas});

  final Apariencia apariencia;
  final Usuario usuario;
  final int? alertas;
  final VoidCallback? alAbrirAlertas;

  @override
  Widget build(BuildContext context) {
    final fondo = _fondoCabecera(apariencia, usuario);
    final claro = ThemeData.estimateBrightnessForColor(fondo) == Brightness.light;
    final texto = claro ? const Color(0xFF0F172A) : Colors.white;
    final tenue = claro ? const Color(0xFF475569) : const Color(0xFFCBD5E1);
    final empresa = usuario.esSuperAdmin ? 'Plataforma NexoMRP' : (apariencia.nombreEmpresa ?? 'NexoMRP');
    return Container(
      color: fondo,
      child: SafeArea(
        bottom: false,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 8, 22),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  Container(
                    width: 44,
                    height: 44,
                    padding: const EdgeInsets.all(5),
                    decoration: BoxDecoration(color: Colors.white, borderRadius: BorderRadius.circular(12)),
                    child: apariencia.logo != null && !usuario.esSuperAdmin
                        ? Image.memory(
                            apariencia.logo!,
                            fit: BoxFit.contain,
                            errorBuilder: (_, _, _) => Image.asset('assets/logo-nexo.png'),
                          )
                        : Image.asset('assets/logo-nexo.png', fit: BoxFit.contain),
                  ),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          empresa,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: TextStyle(color: texto, fontSize: 16, fontWeight: FontWeight.w800),
                        ),
                        Text(
                          empresa == 'NexoMRP' ? 'Planificación de producción' : 'NexoMRP',
                          style: TextStyle(color: tenue, fontSize: 12),
                        ),
                      ],
                    ),
                  ),
                  if (alAbrirAlertas != null)
                    IconButton(
                      tooltip: 'Alertas',
                      onPressed: alAbrirAlertas,
                      icon: Badge(
                        isLabelVisible: (alertas ?? 0) > 0,
                        label: Text('${(alertas ?? 0) > 99 ? '99+' : alertas}'),
                        child: Icon(Icons.notifications_outlined, color: texto),
                      ),
                    ),
                ],
              ),
              const SizedBox(height: 20),
              Text(
                'Hola, ${usuario.primerNombre}',
                style: TextStyle(color: texto, fontSize: 26, fontWeight: FontWeight.w800),
              ),
              const SizedBox(height: 6),
              Wrap(
                spacing: 8,
                runSpacing: 6,
                children: [
                  _Pastilla(texto: usuario.nivelEtiqueta, colorTexto: texto),
                  if (!usuario.esSuperAdmin)
                    for (final rol in usuario.roles.where((r) => r != 'ADMINISTRADOR').take(2))
                      _Pastilla(texto: etiqueta(rol), colorTexto: texto),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _Pastilla extends StatelessWidget {
  const _Pastilla({required this.texto, required this.colorTexto});

  final String texto;
  final Color colorTexto;

  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
    decoration: BoxDecoration(
      color: colorTexto.withValues(alpha: 0.12),
      borderRadius: BorderRadius.circular(999),
      border: Border.all(color: colorTexto.withValues(alpha: 0.25)),
    ),
    child: Text(
      texto,
      style: TextStyle(color: colorTexto, fontSize: 12, fontWeight: FontWeight.w600),
    ),
  );
}

class _Cifra extends StatelessWidget {
  const _Cifra({
    required this.icono,
    required this.titulo,
    required this.valor,
    this.detalle,
    this.destacada = false,
    this.alTocar,
  });

  final IconData icono;
  final String titulo;

  /// null mientras carga o si no se pudo consultar.
  final String? valor;
  final String? detalle;
  final bool destacada;
  final VoidCallback? alTocar;

  @override
  Widget build(BuildContext context) {
    final esquema = Theme.of(context).colorScheme;
    final acento = destacada ? esquema.error : esquema.primary;
    return Card(
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: alTocar,
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  Icon(icono, size: 20, color: acento),
                  const SizedBox(width: 6),
                  Expanded(
                    child: Text(
                      titulo,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: TextStyle(fontSize: 12, color: esquema.onSurfaceVariant, fontWeight: FontWeight.w600),
                    ),
                  ),
                ],
              ),
              const Spacer(),
              // Una sola línea: si la cifra es larga, se achica en vez de desbordar la tarjeta.
              FittedBox(
                fit: BoxFit.scaleDown,
                alignment: Alignment.centerLeft,
                child: Text(
                  valor ?? '—',
                  maxLines: 1,
                  style: TextStyle(
                    fontSize: 26,
                    fontWeight: FontWeight.w800,
                    color: destacada ? acento : esquema.onSurface,
                  ),
                ),
              ),
              if (detalle != null)
                Text(
                  detalle!,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(fontSize: 12, color: esquema.onSurfaceVariant),
                ),
            ],
          ),
        ),
      ),
    );
  }
}

class _TarjetaModulo extends StatelessWidget {
  const _TarjetaModulo({required this.modulo, required this.alAbrir});

  final ModuloMovil modulo;
  final VoidCallback alAbrir;

  @override
  Widget build(BuildContext context) {
    final tema = Theme.of(context);
    final esquema = tema.colorScheme;
    return Card(
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: alAbrir,
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Container(
                padding: const EdgeInsets.all(8),
                decoration: BoxDecoration(color: esquema.primaryContainer, borderRadius: BorderRadius.circular(10)),
                child: Icon(modulo.icono, size: 24, color: esquema.onPrimaryContainer),
              ),
              // Título a la misma altura en todas las tarjetas, aunque la descripción ocupe una línea.
              const SizedBox(height: 14),
              Text(modulo.titulo, style: tema.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
              const SizedBox(height: 2),
              Text(
                modulo.descripcion,
                maxLines: 2,
                overflow: TextOverflow.ellipsis,
                style: tema.textTheme.bodySmall?.copyWith(color: esquema.onSurfaceVariant),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
