import 'package:flutter/material.dart';

import '../modelos.dart';
import '../servicios/api.dart';
import '../servicios/sesion.dart';
import '../widgets/comunes.dart';

Future<List<CorridaMrp>> _listarCorridas(ApiCliente api) async {
  final datos = await api.get('/api/mrp/corridas') as List;
  final corridas = datos.map((c) => CorridaMrp.desdeJson(c as Map<String, dynamic>)).toList();
  // La más reciente primero.
  corridas.sort((a, b) => (b.fecha ?? DateTime(0)).compareTo(a.fecha ?? DateTime(0)));
  return corridas;
}

class MrpPantalla extends StatefulWidget {
  const MrpPantalla({super.key});

  @override
  State<MrpPantalla> createState() => _MrpPantallaState();
}

class _MrpPantallaState extends State<MrpPantalla> {
  final _lista = GlobalKey<VistaRemotaState<List<CorridaMrp>>>();
  bool _ejecutando = false;

  Future<void> _ejecutar() async {
    final seguir = await confirmar(context,
        titulo: 'Ejecutar MRP',
        mensaje: 'Se calcularán las necesidades de materiales con el plan maestro, el inventario y las '
            'listas de materiales actuales.',
        accion: 'Ejecutar');
    if (!seguir || !mounted) return;
    setState(() => _ejecutando = true);
    try {
      final datos = await SesionAlcance.leer(context).api.post('/api/mrp/ejecutar', {});
      if (!mounted) return;
      final corrida = CorridaMrp.desdeJson(datos as Map<String, dynamic>);
      avisar(context, 'Corrida ${corrida.codigo}: ${contar(corrida.ordenes, 'orden', 'órdenes')} planificadas.');
      await _lista.currentState?.recargar();
    } on ApiError catch (e) {
      if (mounted) mostrarError(context, e);
    } finally {
      if (mounted) setState(() => _ejecutando = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final puedeEjecutar = SesionAlcance.de(context).usuario?.tienePermiso('MRP_EJECUTAR') ?? false;
    return Scaffold(
      appBar: AppBar(title: const Text('Planificación MRP')),
      floatingActionButton: puedeEjecutar
          ? FloatingActionButton.extended(
              onPressed: _ejecutando ? null : _ejecutar,
              icon: _ejecutando
                  ? const SizedBox.square(dimension: 18, child: CircularProgressIndicator(strokeWidth: 2))
                  : const Icon(Icons.play_arrow),
              label: const Text('Ejecutar MRP'),
            )
          : null,
      body: VistaRemota<List<CorridaMrp>>(
        key: _lista,
        cargar: _listarCorridas,
        construir: (context, corridas) {
          if (corridas.isEmpty) {
            return MensajeEstado(
              icono: Icons.account_tree_outlined,
              titulo: 'Todavía no se ejecutó el MRP',
              detalle: puedeEjecutar
                  ? 'Ejecuta la primera corrida con el botón de abajo.'
                  : 'Cuando planificación ejecute el MRP, las corridas aparecerán aquí.',
            );
          }
          return ListView.separated(
            padding: const EdgeInsets.only(bottom: 96),
            itemCount: corridas.length,
            separatorBuilder: (_, _) => const Divider(height: 1),
            itemBuilder: (context, i) {
              final corrida = corridas[i];
              return ListTile(
                title: Text(corrida.codigo),
                subtitle: Text('${formatoFechaHora(corrida.fecha)} · ${etiqueta(corrida.tipo)}\n'
                    '${contar(corrida.articulos, 'artículo')} · ${contar(corrida.ordenes, 'orden', 'órdenes')}'),
                isThreeLine: true,
                trailing: Insignia(etiqueta(corrida.estado)),
                onTap: () => Navigator.of(context).push(
                  MaterialPageRoute<void>(builder: (_) => _CorridaPantalla(corrida: corrida)),
                ),
              );
            },
          );
        },
      ),
    );
  }
}

class _CorridaPantalla extends StatelessWidget {
  _CorridaPantalla({required this.corrida});

  final CorridaMrp corrida;
  final lista = GlobalKey<VistaRemotaState<List<OrdenPlanificada>>>();

  /// Mantener pulsada una orden para liberarla, cancelarla o reabrirla.
  Future<void> _elegirEstado(BuildContext context, OrdenPlanificada orden, GlobalKey<VistaRemotaState<List<OrdenPlanificada>>> lista) async {
    final opciones = {
      if (orden.estado == 'PLANIFICADA') 'LIBERADA': 'Liberar la orden',
      if (orden.estado == 'CANCELADA') 'PLANIFICADA': 'Reabrir la orden',
      if (orden.estado != 'CANCELADA') 'CANCELADA': 'Cancelar la orden',
    };
    final estado = await showModalBottomSheet<String>(
      context: context,
      builder: (hoja) => SafeArea(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            ListTile(title: Text('${orden.codigoArticulo} · ${orden.descripcionArticulo}')),
            for (final opcion in opciones.entries)
              ListTile(title: Text(opcion.value), onTap: () => Navigator.of(hoja).pop(opcion.key)),
          ],
        ),
      ),
    );
    if (estado == null || !context.mounted) return;
    try {
      await SesionAlcance.leer(context).api.patch('/api/mrp/ordenes/${orden.id}/estado', {'estado': estado});
      await lista.currentState?.recargar();
    } on ApiError catch (e) {
      if (context.mounted) mostrarError(context, e);
    }
  }

  @override
  Widget build(BuildContext context) {
    final puedeEjecutar = SesionAlcance.de(context).usuario?.tienePermiso('MRP_EJECUTAR') ?? false;
    return DefaultTabController(
      length: 2,
      child: Scaffold(
        appBar: AppBar(
          title: Text(corrida.codigo),
          bottom: const TabBar(tabs: [Tab(text: 'Órdenes planificadas'), Tab(text: 'Excepciones')]),
        ),
        body: TabBarView(
          children: [
            VistaRemota<List<OrdenPlanificada>>(
              key: lista,
              cargar: (api) async {
                final datos = await api.get('/api/mrp/corridas/${corrida.id}/ordenes') as List;
                return datos.map((o) => OrdenPlanificada.desdeJson(o as Map<String, dynamic>)).toList();
              },
              construir: (context, ordenes) => ordenes.isEmpty
                  ? const MensajeEstado(icono: Icons.event_available_outlined, titulo: 'La corrida no generó órdenes')
                  : ListView.separated(
                      itemCount: ordenes.length,
                      separatorBuilder: (_, _) => const Divider(height: 1),
                      itemBuilder: (context, i) {
                        final orden = ordenes[i];
                        return ListTile(
                          title: Text('${orden.codigoArticulo} · ${orden.descripcionArticulo}'),
                          subtitle: Text('Liberar ${formatoFecha(orden.fechaLiberacion)} · '
                              'necesaria ${formatoFecha(orden.fechaRequerida)}\n${etiqueta(orden.estado)}'),
                          isThreeLine: true,
                          onLongPress: puedeEjecutar ? () => _elegirEstado(context, orden, lista) : null,
                          trailing: Column(
                            mainAxisAlignment: MainAxisAlignment.center,
                            crossAxisAlignment: CrossAxisAlignment.end,
                            children: [
                              Text(formatoCantidad(orden.cantidad), style: Theme.of(context).textTheme.titleSmall),
                              Text(etiqueta(orden.tipo), style: Theme.of(context).textTheme.labelSmall),
                            ],
                          ),
                        );
                      },
                    ),
            ),
            VistaRemota<List<ExcepcionMrp>>(
              cargar: (api) async {
                final datos = await api.get('/api/mrp/corridas/${corrida.id}/excepciones') as List;
                return datos.map((e) => ExcepcionMrp.desdeJson(e as Map<String, dynamic>)).toList();
              },
              construir: (context, excepciones) => excepciones.isEmpty
                  ? const MensajeEstado(icono: Icons.check_circle_outline, titulo: 'Sin excepciones')
                  : ListView.separated(
                      itemCount: excepciones.length,
                      separatorBuilder: (_, _) => const Divider(height: 1),
                      itemBuilder: (context, i) {
                        final excepcion = excepciones[i];
                        return ListTile(
                          leading: Icon(
                            excepcion.resuelto ? Icons.check_circle_outline : Icons.warning_amber_outlined,
                            color: excepcion.resuelto ? Colors.green.shade700 : Colors.orange.shade800,
                          ),
                          title: Text('${excepcion.codigoArticulo} · ${etiqueta(excepcion.tipo)}'),
                          subtitle: Text(excepcion.descripcion),
                        );
                      },
                    ),
            ),
          ],
        ),
      ),
    );
  }
}
