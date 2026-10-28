import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../modelos.dart';
import '../servicios/api.dart';
import '../servicios/sesion.dart';
import '../widgets/comunes.dart';
import 'articulos.dart';
import 'escaner.dart';

Future<List<Saldo>> listarSaldos(ApiCliente api, {int? articuloId, int? almacenId}) async {
  final filtros = {
    if (articuloId != null) 'articuloId': '$articuloId',
    if (almacenId != null) 'almacenId': '$almacenId',
  };
  final consulta = filtros.isEmpty ? '' : '?${Uri(queryParameters: filtros).query}';
  final datos = await api.get('/api/saldos$consulta') as List;
  return datos.map((s) => Saldo.desdeJson(s as Map<String, dynamic>)).toList();
}

class ExistenciasPantalla extends StatefulWidget {
  const ExistenciasPantalla({super.key});

  @override
  State<ExistenciasPantalla> createState() => _ExistenciasPantallaState();
}

class _ExistenciasPantallaState extends State<ExistenciasPantalla> {
  final _buscador = TextEditingController();
  int? _almacen;

  @override
  void dispose() {
    _buscador.dispose();
    super.dispose();
  }

  bool _coincide(Saldo saldo) {
    final t = _buscador.text.trim().toLowerCase();
    return (_almacen == null || saldo.idAlmacen == _almacen) &&
        (t.isEmpty ||
            saldo.codigoArticulo.toLowerCase().contains(t) ||
            saldo.descripcionArticulo.toLowerCase().contains(t));
  }

  Future<void> _escanear() async {
    final codigo = await escanearCodigo(context);
    if (codigo != null && mounted) setState(() => _buscador.text = codigo);
  }

  @override
  Widget build(BuildContext context) {
    final tema = Theme.of(context);
    return Scaffold(
      appBar: AppBar(
        title: const Text('Existencias'),
        actions: [IconButton(tooltip: 'Escanear', icon: const Icon(Icons.qr_code_scanner), onPressed: _escanear)],
      ),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 8, 16, 4),
            child: TextField(
              controller: _buscador,
              autocorrect: false,
              enableSuggestions: false,
              decoration: InputDecoration(
                prefixIcon: const Icon(Icons.search),
                hintText: 'Buscar artículo',
                suffixIcon: _buscador.text.isEmpty
                    ? null
                    : IconButton(
                        tooltip: 'Limpiar',
                        icon: const Icon(Icons.close),
                        onPressed: () => setState(_buscador.clear),
                      ),
              ),
              onChanged: (_) => setState(() {}),
            ),
          ),
          Expanded(
            child: VistaRemota<List<Saldo>>(
              cargar: listarSaldos,
              construir: (context, saldos) {
                final almacenes = {for (final s in saldos) s.idAlmacen: s.almacen};
                final visibles = saldos.where(_coincide).toList();
                return ListView(
                  padding: const EdgeInsets.only(bottom: 24),
                  children: [
                    if (almacenes.length > 1)
                      SizedBox(
                        height: 48,
                        child: ListView(
                          scrollDirection: Axis.horizontal,
                          padding: const EdgeInsets.symmetric(horizontal: 12),
                          children: [
                            Padding(
                              padding: const EdgeInsets.all(4),
                              child: ChoiceChip(
                                label: const Text('Todos'),
                                selected: _almacen == null,
                                onSelected: (_) => setState(() => _almacen = null),
                              ),
                            ),
                            for (final almacen in almacenes.entries)
                              Padding(
                                padding: const EdgeInsets.all(4),
                                child: ChoiceChip(
                                  label: Text(almacen.value),
                                  selected: _almacen == almacen.key,
                                  onSelected: (_) => setState(() => _almacen = almacen.key),
                                ),
                              ),
                          ],
                        ),
                      ),
                    if (visibles.isEmpty)
                      Padding(
                        padding: const EdgeInsets.all(32),
                        child: Text(
                          saldos.isEmpty
                              ? 'Todavía no hay existencias registradas.'
                              : 'Ningún saldo coincide con la búsqueda.',
                          textAlign: TextAlign.center,
                          style: TextStyle(color: tema.colorScheme.onSurfaceVariant),
                        ),
                      ),
                    for (final saldo in visibles)
                      ListTile(
                        title: Text(saldo.descripcionArticulo),
                        subtitle: Text('${saldo.codigoArticulo} · ${saldo.almacen}'),
                        trailing: Text(
                          '${formatoCantidad(saldo.cantidad)} ${saldo.unidad}',
                          style: tema.textTheme.titleSmall?.copyWith(
                            color: saldo.cantidad <= 0 ? tema.colorScheme.error : null,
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

/// Registra entradas, salidas y ajustes; el artículo se elige escaneando su código.
class MovimientoPantalla extends StatefulWidget {
  const MovimientoPantalla({super.key, this.articulo});

  final Articulo? articulo;

  @override
  State<MovimientoPantalla> createState() => _MovimientoPantallaState();
}

class _MovimientoPantallaState extends State<MovimientoPantalla> {
  static const _tipos = {
    'ENTRADA': 'Entrada',
    'SALIDA': 'Salida',
    'AJUSTE_POSITIVO': 'Ajuste +',
    'AJUSTE_NEGATIVO': 'Ajuste −',
  };

  final _formulario = GlobalKey<FormState>();
  final _cantidad = TextEditingController();
  final _motivo = TextEditingController();

  Articulo? _articulo;
  List<Almacen>? _almacenes;
  String? _errorAlmacenes;
  List<Ubicacion> _ubicaciones = const [];
  int? _almacen;
  int? _ubicacion;
  String _tipo = 'ENTRADA';
  double? _disponible;
  bool _buscando = false;
  bool _guardando = false;

  bool get _resta => _tipo == 'SALIDA' || _tipo == 'AJUSTE_NEGATIVO';

  @override
  void initState() {
    super.initState();
    _articulo = widget.articulo;
    _cargarAlmacenes();
  }

  @override
  void dispose() {
    _cantidad.dispose();
    _motivo.dispose();
    super.dispose();
  }

  Future<void> _cargarAlmacenes() async {
    final api = SesionAlcance.leer(context).api;
    setState(() => _errorAlmacenes = null);
    try {
      final datos = await api.get('/api/almacenes') as List;
      final almacenes = datos.map((a) => Almacen.desdeJson(a as Map<String, dynamic>)).where((a) => a.activo).toList();
      if (!mounted) return;
      setState(() => _almacenes = almacenes);
      if (almacenes.length == 1) await _elegirAlmacen(almacenes.first.id);
    } on ApiError catch (e) {
      if (!mounted) return;
      if (e.sinSesion) {
        mostrarError(context, e);
      } else {
        setState(() => _errorAlmacenes = e.mensaje);
      }
    }
  }

  Future<void> _elegirAlmacen(int? id) async {
    setState(() {
      _almacen = id;
      _ubicacion = null;
      _ubicaciones = const [];
    });
    if (id == null) return;
    final api = SesionAlcance.leer(context).api;
    try {
      final datos = await api.get('/api/almacenes/$id/ubicaciones') as List;
      if (!mounted || _almacen != id) return;
      setState(() => _ubicaciones = datos.map((u) => Ubicacion.desdeJson(u as Map<String, dynamic>)).toList());
    } on ApiError catch (e) {
      if (mounted) mostrarError(context, e);
    }
    await _actualizarDisponible();
  }

  /// Existencia actual del artículo en el almacén elegido (solo si el usuario puede consultarla).
  Future<void> _actualizarDisponible() async {
    final articulo = _articulo;
    final almacen = _almacen;
    final sesion = SesionAlcance.leer(context);
    if (articulo == null || almacen == null || !sesion.usuario!.tienePermiso('INVENTARIO_CONSULTAR')) {
      setState(() => _disponible = null);
      return;
    }
    try {
      final saldos = await listarSaldos(sesion.api, articuloId: articulo.id, almacenId: almacen);
      if (!mounted || _articulo?.id != articulo.id || _almacen != almacen) return;
      setState(() => _disponible = saldos.fold<double>(0, (total, s) => total + s.cantidad));
    } on ApiError {
      if (mounted) setState(() => _disponible = null);
    }
  }

  Future<void> _elegirArticulo({required bool conCamara}) async {
    final codigo = conCamara ? await escanearCodigo(context) : await pedirCodigoManual(context);
    if (codigo == null || !mounted) return;
    final api = SesionAlcance.leer(context).api;
    setState(() => _buscando = true);
    try {
      final articulo = await buscarArticuloPorCodigo(api, codigo);
      if (!mounted) return;
      if (articulo == null) {
        HapticFeedback.heavyImpact();
        avisar(context, 'No hay ningún artículo con el código $codigo.', error: true);
      } else if (!articulo.activo) {
        HapticFeedback.heavyImpact();
        avisar(context, 'El artículo ${articulo.codigo} está inactivo.', error: true);
      } else {
        setState(() => _articulo = articulo);
        await _actualizarDisponible();
      }
    } on ApiError catch (e) {
      if (mounted) mostrarError(context, e);
    } finally {
      if (mounted) setState(() => _buscando = false);
    }
  }

  double? _leerCantidad(String? texto) => double.tryParse((texto ?? '').trim().replaceAll(',', '.'));

  Future<void> _guardar() async {
    if (_articulo == null) {
      avisar(context, 'Escanea o escribe el código del artículo.', error: true);
      return;
    }
    if (!_formulario.currentState!.validate()) return;
    final api = SesionAlcance.leer(context).api;
    final articulo = _articulo!;
    setState(() => _guardando = true);
    try {
      final respuesta = await api.post('/api/movimientos', {
        'idArticulo': articulo.id,
        'idAlmacen': _almacen,
        'idUbicacion': _ubicacion,
        'tipo': _tipo,
        'cantidad': _leerCantidad(_cantidad.text),
        'motivo': _motivo.text.trim(),
      }) as Map<String, dynamic>;
      if (!mounted) return;
      HapticFeedback.mediumImpact();
      final saldo = respuesta['saldoResultante'];
      final unidad = (respuesta['unidadMedida'] ?? articulo.unidad).toString();
      avisar(
        context,
        saldo is num
            ? '${_tipos[_tipo]} registrada. Existencia: ${formatoCantidad(saldo.toDouble())} $unidad'
            : '${_tipos[_tipo]} registrada.',
      );
      _cantidad.clear();
      _motivo.clear();
      if (saldo is num) {
        setState(() => _disponible = saldo.toDouble());
      } else {
        await _actualizarDisponible();
      }
    } on ApiError catch (e) {
      HapticFeedback.heavyImpact();
      if (mounted) mostrarError(context, e);
    } finally {
      if (mounted) setState(() => _guardando = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final tema = Theme.of(context);
    final articulo = _articulo;
    final almacenes = _almacenes;

    return Scaffold(
      appBar: AppBar(title: const Text('Registrar movimiento')),
      body: Form(
        key: _formulario,
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            Text('Artículo', style: tema.textTheme.titleSmall),
            const SizedBox(height: 8),
            if (articulo == null)
              Row(
                children: [
                  Expanded(
                    child: FilledButton.icon(
                      onPressed: _buscando ? null : () => _elegirArticulo(conCamara: true),
                      icon: const Icon(Icons.qr_code_scanner),
                      label: const Text('Escanear'),
                    ),
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: OutlinedButton.icon(
                      onPressed: _buscando ? null : () => _elegirArticulo(conCamara: false),
                      icon: const Icon(Icons.keyboard_outlined),
                      label: const Text('Escribir'),
                    ),
                  ),
                ],
              )
            else
              Card(
                child: ListTile(
                  leading: const Icon(Icons.category_outlined),
                  title: Text(articulo.descripcion),
                  subtitle: Text('${articulo.codigo} · ${articulo.unidad}'),
                  trailing: IconButton(
                    tooltip: 'Escanear otro artículo',
                    icon: const Icon(Icons.qr_code_scanner),
                    onPressed: _buscando ? null : () => _elegirArticulo(conCamara: true),
                  ),
                ),
              ),
            if (_buscando) const Padding(padding: EdgeInsets.only(top: 8), child: LinearProgressIndicator()),
            const SizedBox(height: 20),
            if (_errorAlmacenes != null)
              ListTile(
                contentPadding: EdgeInsets.zero,
                leading: Icon(Icons.error_outline, color: tema.colorScheme.error),
                title: Text(_errorAlmacenes!),
                trailing: TextButton(onPressed: _cargarAlmacenes, child: const Text('Reintentar')),
              )
            else if (almacenes == null)
              const LinearProgressIndicator()
            else if (almacenes.isEmpty)
              const Text('No hay almacenes activos. Créalos desde la web.')
            else ...[
              DropdownButtonFormField<int>(
                initialValue: _almacen,
                decoration: const InputDecoration(labelText: 'Almacén'),
                items: [
                  for (final almacen in almacenes) DropdownMenuItem(value: almacen.id, child: Text(almacen.nombre)),
                ],
                validator: (valor) => valor == null ? 'Elige el almacén' : null,
                onChanged: _guardando ? null : _elegirAlmacen,
              ),
              if (_ubicaciones.isNotEmpty) ...[
                const SizedBox(height: 12),
                DropdownButtonFormField<int?>(
                  key: ValueKey('ubicaciones-$_almacen'),
                  initialValue: _ubicacion,
                  decoration: const InputDecoration(labelText: 'Ubicación (opcional)'),
                  items: [
                    const DropdownMenuItem<int?>(value: null, child: Text('Sin ubicación')),
                    for (final ubicacion in _ubicaciones)
                      DropdownMenuItem<int?>(value: ubicacion.id, child: Text(ubicacion.nombre)),
                  ],
                  onChanged: _guardando ? null : (valor) => setState(() => _ubicacion = valor),
                ),
              ],
            ],
            if (_disponible != null && articulo != null) ...[
              const SizedBox(height: 8),
              Text(
                'Existencia actual: ${formatoCantidad(_disponible!)} ${articulo.unidad}',
                style: TextStyle(color: tema.colorScheme.onSurfaceVariant),
              ),
            ],
            const SizedBox(height: 20),
            Text('Tipo de movimiento', style: tema.textTheme.titleSmall),
            const SizedBox(height: 8),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                for (final tipo in _tipos.entries)
                  ChoiceChip(
                    label: Text(tipo.value),
                    selected: _tipo == tipo.key,
                    onSelected: _guardando ? null : (_) => setState(() => _tipo = tipo.key),
                  ),
              ],
            ),
            const SizedBox(height: 20),
            TextFormField(
              controller: _cantidad,
              keyboardType: const TextInputType.numberWithOptions(decimal: true),
              decoration: InputDecoration(labelText: 'Cantidad', suffixText: articulo?.unidad),
              validator: (texto) {
                final cantidad = _leerCantidad(texto);
                if (cantidad == null || cantidad <= 0) return 'Escribe una cantidad mayor que cero';
                if (_resta && _disponible != null && cantidad > _disponible!) {
                  return 'Supera la existencia actual (${formatoCantidad(_disponible!)})';
                }
                return null;
              },
            ),
            const SizedBox(height: 12),
            TextFormField(
              controller: _motivo,
              maxLength: 255,
              textCapitalization: TextCapitalization.sentences,
              decoration: const InputDecoration(labelText: 'Motivo', hintText: 'Ej.: recepción de compra'),
              validator: (texto) => (texto ?? '').trim().isEmpty ? 'Escribe el motivo' : null,
            ),
            const SizedBox(height: 12),
            FilledButton.icon(
              onPressed: _guardando || almacenes == null || almacenes.isEmpty ? null : _guardar,
              icon: _guardando
                  ? const SizedBox.square(dimension: 18, child: CircularProgressIndicator(strokeWidth: 2))
                  : const Icon(Icons.check),
              label: const Text('Registrar'),
            ),
          ],
        ),
      ),
    );
  }
}
