import 'package:flutter/material.dart';

import '../modelos.dart';
import '../servicios/api.dart';
import '../widgets/comunes.dart';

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
              cargar: _listarEmpresas,
              construir: (context, empresas) {
                final t = _buscador.text.trim().toLowerCase();
                final visibles = empresas
                    .where((e) => t.isEmpty || e.razonSocial.toLowerCase().contains(t) || e.nit.contains(t))
                    .toList();
                final activas = empresas.where((e) => e.estado == 'ACTIVA').length;
                final tema = Theme.of(context);
                return ListView(
                  padding: const EdgeInsets.fromLTRB(16, 0, 16, 24),
                  children: [
                    Row(
                      children: [
                        _Cifra(valor: '${empresas.length}', texto: 'empresas'),
                        const SizedBox(width: 12),
                        _Cifra(valor: '$activas', texto: 'activas'),
                        const SizedBox(width: 12),
                        _Cifra(valor: '${empresas.length - activas}', texto: 'por atender'),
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
                          child: Padding(
                            padding: const EdgeInsets.all(14),
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Row(
                                  children: [
                                    Expanded(child: Text(empresa.razonSocial, style: tema.textTheme.titleMedium)),
                                    Insignia(etiqueta(empresa.estado), color: _color(context, empresa.estado)),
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
                              ],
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
