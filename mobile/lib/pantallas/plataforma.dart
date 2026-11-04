import 'package:flutter/material.dart';

import '../servicios/api.dart';
import '../servicios/sesion.dart';
import '../widgets/comunes.dart';

const _movimientos = {
  'PAGO_TARJETA': 'Pago con tarjeta',
  'PAGO_COMPROBANTE': 'Comprobante aprobado solo',
  'APROBAR_PAGO': 'Pago aprobado',
  'RECHAZAR_PAGO': 'Pago rechazado',
  'APROBAR_UPGRADE': 'Cambio de plan aprobado',
  'RECHAZAR_UPGRADE': 'Cambio de plan rechazado',
  'AJUSTE_SUPER_ADMIN': 'Ajuste de la plataforma',
  'ALTA_PLATAFORMA': 'Alta desde la consola',
};

class _DatosPagos {
  _DatosPagos(this.ajustes, this.movimientos);

  final Map<String, dynamic> ajustes;
  final List<Map<String, dynamic>> movimientos;
}

Future<_DatosPagos> _cargarPagos(ApiCliente api) async {
  final ajustes = await api.get('/api/saas/superadmin/ajustes') as Map<String, dynamic>;
  final movimientos = await api.get('/api/saas/superadmin/pagos') as List;
  return _DatosPagos(ajustes['ajustes'] as Map<String, dynamic>, movimientos.cast<Map<String, dynamic>>());
}

/// Cobros de todas las empresas y la aprobación automática de los comprobantes.
class PagosPantalla extends StatefulWidget {
  const PagosPantalla({super.key});

  @override
  State<PagosPantalla> createState() => _PagosPantallaState();
}

class _PagosPantallaState extends State<PagosPantalla> {
  final _vista = GlobalKey<VistaRemotaState<_DatosPagos>>();

  Future<void> _cambiar(Map<String, dynamic> ajustes, bool aprobar) async {
    try {
      await SesionAlcance.leer(context).api.put('/api/saas/superadmin/ajustes', {...ajustes, 'aprobarComprobantes': aprobar});
      if (!mounted) return;
      avisar(context, aprobar ? 'Los comprobantes se aprobarán solos.' : 'Los comprobantes esperarán tu aprobación.');
      await _vista.currentState?.recargar();
    } on ApiError catch (e) {
      if (mounted) mostrarError(context, e);
    }
  }

  @override
  Widget build(BuildContext context) {
    final tema = Theme.of(context);
    return Scaffold(
      appBar: AppBar(title: const Text('Pagos')),
      body: VistaRemota<_DatosPagos>(
        key: _vista,
        cargar: _cargarPagos,
        construir: (context, datos) => ListView(
          padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
          children: [
            Card(
              child: SwitchListTile(
                title: const Text('Aprobar QR y transferencia automáticamente'),
                subtitle: const Text('La tarjeta siempre se activa sola. Con QR o transferencia el banco no avisa a NexoMRP: '
                    'encendido, el plan se activa al momento y lo revisas después; apagado, espera tu aprobación.'),
                value: datos.ajustes['aprobarComprobantes'] == true,
                onChanged: (valor) => _cambiar(datos.ajustes, valor),
              ),
            ),
            const SizedBox(height: 8),
            if (datos.movimientos.isEmpty)
              const MensajeEstado(icono: Icons.payments_outlined, titulo: 'Todavía no hay movimientos de pago'),
            for (final m in datos.movimientos.take(60))
              Card(
                child: ListTile(
                  title: Text('${m['empresa']}'),
                  subtitle: Text('${_movimientos[m['accion']] ?? m['accion']}'
                      '${m['detalle'] == null ? '' : '\n${m['detalle']}'}'),
                  isThreeLine: m['detalle'] != null,
                  trailing: Text(formatoFecha(DateTime.tryParse('${m['fecha']}')?.toLocal()), style: tema.textTheme.bodySmall),
                ),
              ),
          ],
        ),
      ),
    );
  }
}

Future<List<Map<String, dynamic>>> _cargarPlanes(ApiCliente api) async =>
    (await api.get('/api/saas/superadmin/planes') as List).cast<Map<String, dynamic>>();

/// Planes de la plataforma: lo que incluye cada uno. Se editan en la web, donde caben todos sus datos.
class PlanesPantalla extends StatelessWidget {
  const PlanesPantalla({super.key});

  static String _limite(Object? valor, String nombre) =>
      valor == null ? '$nombre sin límite' : '${formatoCantidad((valor as num).toDouble())} $nombre';

  @override
  Widget build(BuildContext context) {
    final tema = Theme.of(context);
    return Scaffold(
      appBar: AppBar(title: const Text('Planes')),
      body: VistaRemota<List<Map<String, dynamic>>>(
        cargar: _cargarPlanes,
        construir: (context, planes) => ListView(
          padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
          children: [
            Text('Para cambiar precios, límites o módulos, entra a Planes en la web.', style: tema.textTheme.bodySmall),
            const SizedBox(height: 8),
            for (final plan in planes)
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(14),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Row(
                        children: [
                          Expanded(child: Text(etiqueta('${plan['nombre']}'), style: tema.textTheme.titleMedium)),
                          if (plan['activo'] != true) const Insignia('Retirado'),
                        ],
                      ),
                      Text((plan['precioMensual'] as num) > 0
                              ? 'USD ${formatoCantidad((plan['precioMensual'] as num).toDouble())} al mes'
                              : 'Sin costo, no vence',
                          style: tema.textTheme.titleSmall),
                      const SizedBox(height: 4),
                      Text('${plan['descripcion'] ?? ''}', style: tema.textTheme.bodySmall),
                      const SizedBox(height: 4),
                      Text('${_limite(plan['maxUsuarios'], 'usuarios')} · ${_limite(plan['maxAlmacenes'], 'almacenes')} · '
                          '${_limite(plan['maxArticulos'], 'artículos')}', style: tema.textTheme.bodySmall),
                      Text(contar((plan['empresas'] as num).toInt(), 'empresa'), style: tema.textTheme.bodySmall),
                    ],
                  ),
                ),
              ),
          ],
        ),
      ),
    );
  }
}
