import 'package:flutter/material.dart';

import '../modelos.dart';
import '../servicios/api.dart';
import '../servicios/sesion.dart';
import '../widgets/comunes.dart';

class NotificacionesPantalla extends StatefulWidget {
  const NotificacionesPantalla({super.key});

  @override
  State<NotificacionesPantalla> createState() => _NotificacionesPantallaState();
}

class _NotificacionesPantallaState extends State<NotificacionesPantalla> {
  final _vista = GlobalKey<VistaRemotaState<List<Notificacion>>>();
  bool _soloNoLeidas = false;

  Future<List<Notificacion>> _listar(ApiCliente api) async {
    final datos = await api.get('/api/notificaciones?soloNoLeidas=$_soloNoLeidas') as List;
    return datos.map((n) => Notificacion.desdeJson(n as Map<String, dynamic>)).toList();
  }

  Future<void> _marcar(String ruta) async {
    final api = SesionAlcance.leer(context).api;
    try {
      await api.patch(ruta);
      await _vista.currentState?.recargar();
    } on ApiError catch (e) {
      if (mounted) mostrarError(context, e);
    }
  }

  Color _color(BuildContext context, String severidad) {
    final esquema = Theme.of(context).colorScheme;
    return switch (severidad) {
      'CRITICA' => esquema.error,
      'ADVERTENCIA' => Colors.orange.shade800,
      _ => esquema.primary,
    };
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('Alertas'),
        actions: [
          IconButton(
            tooltip: 'Marcar todas como leídas',
            icon: const Icon(Icons.done_all),
            onPressed: () => _marcar('/api/notificaciones/leer-todas'),
          ),
        ],
      ),
      body: Column(
        children: [
          SwitchListTile(
            title: const Text('Solo no leídas'),
            value: _soloNoLeidas,
            onChanged: (valor) {
              setState(() => _soloNoLeidas = valor);
              _vista.currentState?.recargar();
            },
          ),
          const Divider(height: 1),
          Expanded(
            child: VistaRemota<List<Notificacion>>(
              key: _vista,
              cargar: _listar,
              construir: (context, notificaciones) {
                if (notificaciones.isEmpty) {
                  return const MensajeEstado(icono: Icons.notifications_none, titulo: 'No hay alertas');
                }
                final tema = Theme.of(context);
                return ListView.separated(
                  itemCount: notificaciones.length,
                  separatorBuilder: (_, _) => const Divider(height: 1),
                  itemBuilder: (context, i) {
                    final n = notificaciones[i];
                    return ListTile(
                      leading: Icon(Icons.circle, size: 12, color: n.leida ? tema.colorScheme.outlineVariant : _color(context, n.severidad)),
                      title: Text(
                        n.titulo,
                        style: n.leida ? null : const TextStyle(fontWeight: FontWeight.w600),
                      ),
                      subtitle: Text('${n.detalle}\n${formatoFechaHora(n.creada)}'),
                      isThreeLine: true,
                      trailing: Insignia(etiqueta(n.severidad), color: _color(context, n.severidad)),
                      onTap: n.leida ? null : () => _marcar('/api/notificaciones/${n.id}/leer'),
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
