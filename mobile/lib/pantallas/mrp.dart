import 'package:flutter/material.dart';

import '../modelos.dart';
import '../servicios/api.dart';
import '../widgets/comunes.dart';

Future<List<CorridaMrp>> _listarCorridas(ApiCliente api) async {
  final datos = await api.get('/api/mrp/corridas') as List;
  final corridas = datos.map((c) => CorridaMrp.desdeJson(c as Map<String, dynamic>)).toList();
  // La más reciente primero.
  corridas.sort((a, b) => (b.fecha ?? DateTime(0)).compareTo(a.fecha ?? DateTime(0)));
  return corridas;
}

class MrpPantalla extends StatelessWidget {
  const MrpPantalla({super.key});

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Planificación MRP')),
      body: VistaRemota<List<CorridaMrp>>(
        cargar: _listarCorridas,
        construir: (context, corridas) {
          if (corridas.isEmpty) {
            return const MensajeEstado(
              icono: Icons.account_tree_outlined,
              titulo: 'Todavía no se ejecutó el MRP',
              detalle: 'Las corridas se ejecutan desde la web.',
            );
          }
          return ListView.separated(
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
  const _CorridaPantalla({required this.corrida});

  final CorridaMrp corrida;

  @override
  Widget build(BuildContext context) {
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
                              'necesaria ${formatoFecha(orden.fechaRequerida)}'),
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
