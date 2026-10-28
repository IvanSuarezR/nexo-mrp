import 'package:flutter/material.dart';

import '../modelos.dart';
import '../servicios/api.dart';
import '../servicios/sesion.dart';
import '../widgets/comunes.dart';
import 'formularios.dart';

Future<List<Pedido>> _listarPedidos(ApiCliente api) async {
  final datos = await api.get('/api/pedidos-clientes') as List;
  return datos.map((p) => Pedido.desdeJson(p as Map<String, dynamic>)).toList();
}

Color colorEstadoPedido(BuildContext context, String estado) {
  final esquema = Theme.of(context).colorScheme;
  return switch (estado) {
    'CONFIRMADO' => esquema.primary,
    'EN_PRODUCCION' => Colors.orange.shade800,
    'COMPLETADO' => Colors.green.shade700,
    'CANCELADO' => esquema.error,
    _ => esquema.outline,
  };
}

class PedidosPantalla extends StatefulWidget {
  const PedidosPantalla({super.key});

  @override
  State<PedidosPantalla> createState() => _PedidosPantallaState();
}

class _PedidosPantallaState extends State<PedidosPantalla> {
  static const _estados = ['BORRADOR', 'CONFIRMADO', 'EN_PRODUCCION', 'COMPLETADO', 'CANCELADO'];
  final _lista = GlobalKey<VistaRemotaState<List<Pedido>>>();
  String? _estado;

  Future<void> _abrir(Widget pantalla) async {
    final cambio = await Navigator.of(context).push<bool>(MaterialPageRoute(builder: (_) => pantalla));
    if (cambio == true) await _lista.currentState?.recargar();
  }

  @override
  Widget build(BuildContext context) {
    final puedeCrear = SesionAlcance.de(context).usuario?.tienePermiso('PEDIDOS_CREAR') ?? false;
    return Scaffold(
      appBar: AppBar(title: const Text('Pedidos de clientes')),
      floatingActionButton: puedeCrear
          ? FloatingActionButton.extended(
              onPressed: () => _abrir(const NuevoPedidoPantalla()),
              icon: const Icon(Icons.add),
              label: const Text('Nuevo pedido'),
            )
          : null,
      body: VistaRemota<List<Pedido>>(
        key: _lista,
        cargar: _listarPedidos,
        construir: (context, pedidos) {
          final visibles = pedidos.where((p) => _estado == null || p.estado == _estado).toList();
          return ListView(
            padding: const EdgeInsets.only(bottom: 96),
            children: [
              SizedBox(
                height: 52,
                child: ListView(
                  scrollDirection: Axis.horizontal,
                  padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 4),
                  children: [
                    for (final estado in [null, ..._estados])
                      Padding(
                        padding: const EdgeInsets.all(4),
                        child: ChoiceChip(
                          label: Text(estado == null ? 'Todos' : etiqueta(estado)),
                          selected: _estado == estado,
                          onSelected: (_) => setState(() => _estado = estado),
                        ),
                      ),
                  ],
                ),
              ),
              if (visibles.isEmpty)
                const Padding(
                  padding: EdgeInsets.all(32),
                  child: Text('No hay pedidos con este filtro.', textAlign: TextAlign.center),
                ),
              for (final pedido in visibles)
                ListTile(
                  title: Text(pedido.cliente),
                  subtitle: Text('${pedido.codigo} · entrega ${formatoFecha(pedido.fechaComprometida)}'),
                  trailing: Insignia(etiqueta(pedido.estado), color: colorEstadoPedido(context, pedido.estado)),
                  onTap: () => _abrir(_PedidoDetallePantalla(pedido: pedido)),
                ),
            ],
          );
        },
      ),
    );
  }
}

class _PedidoDetallePantalla extends StatelessWidget {
  const _PedidoDetallePantalla({required this.pedido});

  final Pedido pedido;

  Future<void> _cancelar(BuildContext context) async {
    final seguir = await confirmar(context,
        titulo: 'Cancelar pedido',
        mensaje: 'El pedido ${pedido.codigo} de ${pedido.cliente} dejará de contar para la producción.',
        accion: 'Cancelar pedido',
        destructiva: true);
    if (!seguir || !context.mounted) return;
    try {
      await SesionAlcance.leer(context).api.delete('/api/pedidos-clientes/${pedido.id}');
      if (!context.mounted) return;
      avisar(context, 'Pedido ${pedido.codigo} cancelado.');
      Navigator.of(context).pop(true);
    } on ApiError catch (e) {
      if (context.mounted) mostrarError(context, e);
    }
  }

  @override
  Widget build(BuildContext context) {
    final tema = Theme.of(context);
    final puedeCancelar = (SesionAlcance.de(context).usuario?.tienePermiso('PEDIDOS_CANCELAR') ?? false) &&
        (pedido.estado == 'BORRADOR' || pedido.estado == 'CONFIRMADO');
    return Scaffold(
      appBar: AppBar(
        title: Text(pedido.codigo),
        actions: [
          if (puedeCancelar)
            IconButton(
              tooltip: 'Cancelar pedido',
              icon: const Icon(Icons.cancel_outlined),
              onPressed: () => _cancelar(context),
            ),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Row(
            children: [
              Expanded(child: Text(pedido.cliente, style: tema.textTheme.titleLarge)),
              Insignia(etiqueta(pedido.estado), color: colorEstadoPedido(context, pedido.estado)),
            ],
          ),
          const SizedBox(height: 8),
          Text('Emitido el ${formatoFecha(pedido.fechaEmision)} · entrega comprometida el '
              '${formatoFecha(pedido.fechaComprometida)}'),
          const SizedBox(height: 20),
          Text('Artículos', style: tema.textTheme.titleMedium),
          const SizedBox(height: 8),
          Card(
            child: Column(
              children: [
                if (pedido.lineas.isEmpty) const ListTile(title: Text('El pedido no tiene artículos.')),
                for (final linea in pedido.lineas)
                  ListTile(
                    title: Text(linea.descripcionArticulo),
                    subtitle: Text(linea.codigoArticulo),
                    trailing: Text('${formatoCantidad(linea.cantidad)} ${linea.unidad}', style: tema.textTheme.titleSmall),
                  ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}
