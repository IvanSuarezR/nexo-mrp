import 'package:flutter/material.dart';

import '../modelos.dart';
import '../servicios/api.dart';
import '../servicios/sesion.dart';
import '../widgets/comunes.dart';
import 'empresa_detalle.dart';

Future<List<Empresa>> _listarEmpresas(ApiCliente api) async {
  final datos = await api.get('/api/saas/superadmin/tenants') as List;
  return datos.map((e) => Empresa.desdeJson(e as Map<String, dynamic>)).toList();
}

/// Consola de plataforma: empresas clientes con su plan y el estado de su suscripción.
class EmpresasPantalla extends StatefulWidget {
  const EmpresasPantalla({super.key});

  @override
  State<EmpresasPantalla> createState() => _EmpresasPantallaState();
}

class _EmpresasPantallaState extends State<EmpresasPantalla> {
  final _buscador = TextEditingController();
  final _lista = GlobalKey<VistaRemotaState<List<Empresa>>>();

  Future<void> _accion(Future<void> Function(ApiCliente api) llamada, String hecho) async {
    try {
      await llamada(SesionAlcance.leer(context).api);
      if (!mounted) return;
      avisar(context, hecho);
      await _lista.currentState?.recargar();
    } on ApiError catch (e) {
      if (mounted) mostrarError(context, e);
    }
  }

  Future<void> _nuevaEmpresa() async {
    final creada = await Navigator.of(context)
        .push<bool>(MaterialPageRoute(builder: (_) => const NuevaEmpresaPantalla()));
    if (creada == true) await _lista.currentState?.recargar();
  }

  Future<void> _abrir(Empresa empresa) async {
    await Navigator.of(context).push<void>(MaterialPageRoute(builder: (_) => EmpresaDetallePantalla(empresa: empresa)));
    await _lista.currentState?.recargar();
  }

  Future<void> _aprobar(Empresa empresa) async {
    final detalle = empresa.planSolicitado == null
        ? 'Se activará la suscripción de ${empresa.razonSocial}.'
        : '${empresa.razonSocial} pasará al plan ${etiqueta(empresa.planSolicitado!)}.';
    if (!await confirmar(context, titulo: 'Aprobar pago', mensaje: detalle, accion: 'Aprobar')) return;
    await _accion((api) => api.patch('/api/saas/superadmin/tenants/${empresa.id}/aprobar-pago'), 'Pago aprobado.');
  }

  Future<void> _rechazar(Empresa empresa) async {
    final motivo = await pedirTexto(
      context,
      titulo: 'Rechazar pago',
      etiqueta: 'Motivo del rechazo',
      accion: 'Rechazar',
    );
    if (motivo == null) return;
    await _accion(
      (api) => api.patch('/api/saas/superadmin/tenants/${empresa.id}/rechazar-pago', {'motivo': motivo}),
      'Pago rechazado.',
    );
  }

  Future<void> _cambiarEstado(Empresa empresa, String nuevoEstado) async {
    final suspender = nuevoEstado == 'SUSPENDIDA';
    final motivo = await pedirTexto(
      context,
      titulo: suspender ? 'Suspender ${empresa.razonSocial}' : 'Reactivar ${empresa.razonSocial}',
      etiqueta: 'Motivo',
      accion: suspender ? 'Suspender' : 'Reactivar',
    );
    if (motivo == null) return;
    await _accion(
      (api) => api.patch('/api/saas/superadmin/tenants/${empresa.id}/estado', {
        'nuevoEstado': nuevoEstado,
        'motivo': motivo,
      }),
      suspender ? 'Empresa suspendida.' : 'Empresa reactivada.',
    );
  }

  @override
  void dispose() {
    _buscador.dispose();
    super.dispose();
  }

  Color _color(BuildContext context, String estado) => switch (estado) {
    'ACTIVA' => Colors.green.shade700,
    'PENDIENTE_VERIFICACION' => Colors.orange.shade800,
    'SUSPENDIDA' || 'CANCELADA' || 'VENCIDA' => Theme.of(context).colorScheme.error,
    _ => Theme.of(context).colorScheme.outline,
  };

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Empresas')),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: _nuevaEmpresa,
        icon: const Icon(Icons.add_business_outlined),
        label: const Text('Nueva empresa'),
      ),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
            child: TextField(
              controller: _buscador,
              decoration: const InputDecoration(prefixIcon: Icon(Icons.search), hintText: 'Buscar por nombre o NIT'),
              onChanged: (_) => setState(() {}),
            ),
          ),
          Expanded(
            child: VistaRemota<List<Empresa>>(
              key: _lista,
              cargar: _listarEmpresas,
              construir: (context, empresas) {
                final t = _buscador.text.trim().toLowerCase();
                bool coincide(Empresa e) => t.isEmpty || e.razonSocial.toLowerCase().contains(t) || e.nit.contains(t);
                // Arriba las que esperan algo del Super Admin: primero los pagos por verificar.
                final visibles = [
                  ...empresas.where((e) => coincide(e) && e.pagoPorVerificar),
                  ...empresas.where((e) => coincide(e) && !e.pagoPorVerificar && e.porAtender),
                  ...empresas.where((e) => coincide(e) && !e.porAtender),
                ];
                final activas = empresas.where((e) => e.estado == 'ACTIVA').length;
                final tema = Theme.of(context);
                return ListView(
                  padding: const EdgeInsets.fromLTRB(16, 0, 16, 96),
                  children: [
                    Row(
                      children: [
                        _Cifra(valor: '${empresas.length}', texto: 'empresas'),
                        const SizedBox(width: 12),
                        _Cifra(valor: '$activas', texto: 'activas'),
                        const SizedBox(width: 12),
                        _Cifra(valor: '${empresas.where((e) => e.porAtender).length}', texto: 'por atender'),
                      ],
                    ),
                    const SizedBox(height: 12),
                    if (visibles.isEmpty)
                      const Padding(
                        padding: EdgeInsets.all(32),
                        child: Text('Ninguna empresa coincide con la búsqueda.', textAlign: TextAlign.center),
                      ),
                    for (final empresa in visibles)
                      Padding(
                        padding: const EdgeInsets.only(bottom: 8),
                        child: Card(
                          clipBehavior: Clip.antiAlias,
                          child: InkWell(
                            onTap: () => _abrir(empresa),
                            child: Padding(
                              padding: const EdgeInsets.all(14),
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Row(
                                    children: [
                                      Expanded(child: Text(empresa.razonSocial, style: tema.textTheme.titleMedium)),
                                      Insignia(etiqueta(empresa.estado), color: _color(context, empresa.estado)),
                                      if (empresa.estado == 'ACTIVA' || empresa.estado == 'SUSPENDIDA')
                                        PopupMenuButton<String>(
                                          tooltip: 'Más acciones',
                                          onSelected: (estado) => _cambiarEstado(empresa, estado),
                                          itemBuilder: (_) => [
                                            if (empresa.estado == 'ACTIVA')
                                              const PopupMenuItem(
                                                value: 'SUSPENDIDA',
                                                child: Text('Suspender empresa'),
                                              ),
                                            if (empresa.estado == 'SUSPENDIDA')
                                              const PopupMenuItem(value: 'ACTIVA', child: Text('Reactivar empresa')),
                                          ],
                                        ),
                                    ],
                                  ),
                                  const SizedBox(height: 4),
                                  Text(
                                    'NIT ${empresa.nit} · plan ${etiqueta(empresa.plan)}'
                                    '${empresa.vencimiento == null ? '' : ' · vence ${formatoFecha(empresa.vencimiento)}'}',
                                    style: TextStyle(color: tema.colorScheme.onSurfaceVariant),
                                  ),
                                  const SizedBox(height: 4),
                                  Text(
                                    '${contar(empresa.usuarios, 'usuario')} · ${contar(empresa.articulos, 'artículo')}'
                                    '${empresa.adminEmail == null ? '' : ' · ${empresa.adminEmail}'}',
                                    style: tema.textTheme.bodySmall,
                                  ),
                                  if (empresa.pagoPorVerificar) ...[
                                    const SizedBox(height: 10),
                                    Text(
                                      empresa.planSolicitado == null
                                          ? 'Pago del alta por verificar.'
                                          : 'Pide el plan ${etiqueta(empresa.planSolicitado!)}: pago por verificar.',
                                      style: tema.textTheme.bodySmall?.copyWith(color: Colors.orange.shade800),
                                    ),
                                    const SizedBox(height: 8),
                                    Row(
                                      mainAxisAlignment: MainAxisAlignment.end,
                                      children: [
                                        OutlinedButton(
                                          onPressed: () => _rechazar(empresa),
                                          child: const Text('Rechazar'),
                                        ),
                                        const SizedBox(width: 8),
                                        FilledButton(onPressed: () => _aprobar(empresa), child: const Text('Aprobar')),
                                      ],
                                    ),
                                  ],
                                ],
                              ),
                            ),
                          ),
                        ),
                      ),
                  ],
                );
              },
            ),
          ),
        ],
      ),
    );
  }
}

class _Cifra extends StatelessWidget {
  const _Cifra({required this.valor, required this.texto});

  final String valor;
  final String texto;

  @override
  Widget build(BuildContext context) {
    final tema = Theme.of(context);
    return Expanded(
      child: Card(
        child: Padding(
          padding: const EdgeInsets.symmetric(vertical: 12),
          child: Column(
            children: [
              Text(valor, style: tema.textTheme.headlineSmall?.copyWith(fontWeight: FontWeight.w700)),
              Text(texto, style: tema.textTheme.bodySmall),
            ],
          ),
        ),
      ),
    );
  }
}
