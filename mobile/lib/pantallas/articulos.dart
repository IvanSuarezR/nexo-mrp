import 'package:flutter/material.dart';

import '../modelos.dart';
import '../servicios/api.dart';
import '../servicios/sesion.dart';
import '../widgets/comunes.dart';
import 'escaner.dart';
import 'formularios.dart';
import 'inventario.dart';

Future<List<Articulo>> listarArticulos(ApiCliente api, {String? texto}) async {
  final ruta = texto == null ? '/api/articulos' : '/api/articulos?q=${Uri.encodeQueryComponent(texto)}';
  final datos = await api.get(ruta) as List;
  return datos.map((a) => Articulo.desdeJson(a as Map<String, dynamic>)).toList();
}

/// Artículo cuyo código es exactamente el leído (sin distinguir mayúsculas); null si no existe.
Future<Articulo?> buscarArticuloPorCodigo(ApiCliente api, String codigo) async {
  final buscado = codigo.trim().toLowerCase();
  final candidatos = await listarArticulos(api, texto: codigo.trim());
  for (final articulo in candidatos) {
    if (articulo.codigo.toLowerCase() == buscado) return articulo;
  }
  return null;
}

class ArticulosPantalla extends StatefulWidget {
  const ArticulosPantalla({super.key});

  @override
  State<ArticulosPantalla> createState() => _ArticulosPantallaState();
}

class _ArticulosPantallaState extends State<ArticulosPantalla> {
  final _lista = GlobalKey<VistaRemotaState<List<Articulo>>>();
  String _filtro = '';

  bool get _puedeCrear => SesionAlcance.leer(context).usuario?.tienePermiso('ARTICULOS_CREAR') ?? false;

  Future<void> _escanear() async {
    final codigo = await escanearCodigo(context);
    if (codigo == null || !mounted) return;
    try {
      final articulo = await buscarArticuloPorCodigo(SesionAlcance.leer(context).api, codigo);
      if (!mounted) return;
      if (articulo != null) {
        _abrir(articulo);
      } else if (_puedeCrear) {
        final registrar = await confirmar(context,
            titulo: 'Código nuevo',
            mensaje: 'No hay ningún artículo con el código $codigo. ¿Quieres registrarlo?',
            accion: 'Registrar');
        if (registrar && mounted) await _nuevo(codigo);
      } else {
        avisar(context, 'No hay ningún artículo con el código $codigo.', error: true);
      }
    } on ApiError catch (e) {
      if (mounted) mostrarError(context, e);
    }
  }

  Future<void> _nuevo([String? codigo]) async {
    final creado = await Navigator.of(context).push<Articulo>(
      MaterialPageRoute(builder: (_) => NuevoArticuloPantalla(codigoInicial: codigo)),
    );
    if (creado != null) await _lista.currentState?.recargar();
  }

  void _abrir(Articulo articulo) => Navigator.of(context)
      .push(MaterialPageRoute<void>(builder: (_) => ArticuloDetallePantalla(articulo: articulo)));

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('Artículos'),
        actions: [
          if (SesionAlcance.de(context).usuario?.tienePermiso('ARTICULOS_CREAR') ?? false)
            IconButton(tooltip: 'Nuevo artículo', icon: const Icon(Icons.add), onPressed: _nuevo),
        ],
      ),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: _escanear,
        icon: const Icon(Icons.qr_code_scanner),
        label: const Text('Escanear'),
      ),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
            child: TextField(
              autocorrect: false,
              enableSuggestions: false,
              decoration: const InputDecoration(
                prefixIcon: Icon(Icons.search),
                hintText: 'Buscar por código o descripción',
              ),
              onChanged: (texto) => setState(() => _filtro = texto),
            ),
          ),
          Expanded(
            child: VistaRemota<List<Articulo>>(
              key: _lista,
              cargar: listarArticulos,
              construir: (context, articulos) {
                final visibles = articulos.where((a) => a.coincide(_filtro)).toList();
                if (visibles.isEmpty) {
                  return MensajeEstado(
                    icono: Icons.category_outlined,
                    titulo: articulos.isEmpty ? 'Todavía no hay artículos' : 'Sin resultados',
                    detalle: articulos.isEmpty ? null : 'Ningún artículo coincide con "$_filtro".',
                  );
                }
                return ListView.separated(
                  padding: const EdgeInsets.only(bottom: 96),
                  itemCount: visibles.length,
                  separatorBuilder: (_, _) => const Divider(height: 1),
                  itemBuilder: (context, i) {
                    final articulo = visibles[i];
                    return ListTile(
                      title: Text(articulo.descripcion),
                      subtitle: Text('${articulo.codigo} · ${etiqueta(articulo.tipo ?? '')}'),
                      trailing: articulo.activo
                          ? (articulo.claseAbc == null ? null : Insignia('Clase ${articulo.claseAbc}'))
                          : Insignia('Inactivo', color: Theme.of(context).colorScheme.outline),
                      onTap: () => _abrir(articulo),
                    );
                  },
                );
              },
            ),
          ),
        ],
      ),
    );
  }
}

class ArticuloDetallePantalla extends StatelessWidget {
  const ArticuloDetallePantalla({super.key, required this.articulo});

  final Articulo articulo;

  @override
  Widget build(BuildContext context) {
    final usuario = SesionAlcance.de(context).usuario!;
    final inventario = usuario.tieneModulo('INVENTARIOS');
    final verExistencias = inventario && usuario.tienePermiso('INVENTARIO_CONSULTAR');
    final registrar = inventario && usuario.tienePermiso('INVENTARIO_CREAR') && articulo.activo;
    final tema = Theme.of(context);

    return Scaffold(
      appBar: AppBar(title: Text(articulo.codigo)),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Text(articulo.descripcion, style: tema.textTheme.titleLarge),
          const SizedBox(height: 12),
          Card(
            child: Padding(
              padding: const EdgeInsets.symmetric(vertical: 8),
              child: Column(
                children: [
                  _Dato('Tipo', etiqueta(articulo.tipo ?? '—')),
                  _Dato('Origen', etiqueta(articulo.origen ?? '—')),
                  _Dato('Unidad', articulo.unidad.isEmpty ? '—' : articulo.unidad),
                  _Dato('Tiempo de entrega', articulo.leadTime == null ? '—' : '${articulo.leadTime} días'),
                  _Dato('Clase ABC', articulo.claseAbc ?? 'Sin calcular'),
                  _Dato('Estado', articulo.activo ? 'Activo' : 'Inactivo'),
                ],
              ),
            ),
          ),
          if (verExistencias) ...[
            const SizedBox(height: 20),
            Text('Existencias', style: tema.textTheme.titleMedium),
            const SizedBox(height: 8),
            SizedBox(
              height: 240,
              child: Card(
                clipBehavior: Clip.antiAlias,
                child: VistaRemota<List<Saldo>>(
                  cargar: (api) => listarSaldos(api, articuloId: articulo.id),
                  construir: (context, saldos) => saldos.isEmpty
                      ? const MensajeEstado(icono: Icons.inventory_2_outlined, titulo: 'Sin existencias registradas')
                      : ListView(
                          children: [
                            for (final saldo in saldos)
                              ListTile(
                                dense: true,
                                leading: const Icon(Icons.warehouse_outlined),
                                title: Text(saldo.almacen),
                                trailing: Text(
                                  '${formatoCantidad(saldo.cantidad)} ${saldo.unidad}',
                                  style: tema.textTheme.titleSmall,
                                ),
                              ),
                          ],
                        ),
                ),
              ),
            ),
          ],
          if (registrar) ...[
            const SizedBox(height: 20),
            FilledButton.icon(
              onPressed: () => Navigator.of(context).push(
                MaterialPageRoute<void>(builder: (_) => MovimientoPantalla(articulo: articulo)),
              ),
              icon: const Icon(Icons.swap_vert),
              label: const Text('Registrar movimiento'),
            ),
          ],
        ],
      ),
    );
  }
}

class _Dato extends StatelessWidget {
  const _Dato(this.nombre, this.valor);

  final String nombre;
  final String valor;

  @override
  Widget build(BuildContext context) {
    final tema = Theme.of(context);
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 6),
      child: Row(
        children: [
          Expanded(child: Text(nombre, style: TextStyle(color: tema.colorScheme.onSurfaceVariant))),
          Text(valor, style: tema.textTheme.bodyLarge),
        ],
      ),
    );
  }
}
