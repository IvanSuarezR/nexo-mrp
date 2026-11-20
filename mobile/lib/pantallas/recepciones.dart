import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../modelos.dart';
import '../servicios/api.dart';
import '../servicios/sesion.dart';
import '../widgets/comunes.dart';
import 'escaner.dart';

Future<List<OrdenCompra>> _listarPorRecibir(ApiCliente api) async {
  final datos = await api.get('/api/compras/por-recibir') as List;
  return datos.map((o) => OrdenCompra.desdeJson(o as Map<String, dynamic>)).toList();
}

/// Órdenes de compra aprobadas que el almacén espera. Al abrir una se registra lo que llegó escaneando cada artículo.
class RecepcionesPantalla extends StatefulWidget {
  const RecepcionesPantalla({super.key});

  @override
  State<RecepcionesPantalla> createState() => _RecepcionesPantallaState();
}

class _RecepcionesPantallaState extends State<RecepcionesPantalla> {
  final _lista = GlobalKey<VistaRemotaState<List<OrdenCompra>>>();

  Future<void> _abrir(OrdenCompra orden) async {
    final cambio =
        await Navigator.of(context).push<bool>(MaterialPageRoute(builder: (_) => RecibirOrdenPantalla(orden: orden)));
    if (cambio == true) await _lista.currentState?.recargar();
  }

  @override
  Widget build(BuildContext context) {
    final esquema = Theme.of(context).colorScheme;
    return Scaffold(
      appBar: AppBar(title: const Text('Recibir compras')),
      body: VistaRemota<List<OrdenCompra>>(
        key: _lista,
        cargar: _listarPorRecibir,
        construir: (context, ordenes) {
          if (ordenes.isEmpty) {
            // MensajeEstado ya es desplazable (para tirar y recargar): no va dentro de otra lista.
            return const MensajeEstado(
              icono: Icons.local_shipping_outlined,
              titulo: 'No hay compras por recibir',
              detalle: 'Aquí aparecen las órdenes de compra aprobadas hasta que llegue todo lo pedido.',
            );
          }
          return ListView(
            padding: const EdgeInsets.only(bottom: 24),
            children: [
              for (final orden in ordenes)
                ListTile(
                  leading: const Icon(Icons.local_shipping_outlined),
                  title: Text(orden.proveedor),
                  subtitle: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text('${orden.codigo} · entrega ${formatoFecha(orden.fechaEntrega)} · '
                          '${contar(orden.pendientes.length, 'artículo')} por recibir'),
                      if (orden.atrasada || orden.estado == 'PARCIAL')
                        Padding(
                          padding: const EdgeInsets.only(top: 6),
                          child: Wrap(spacing: 6, runSpacing: 6, children: [
                            if (orden.atrasada) Insignia('Atrasada', color: esquema.error),
                            if (orden.estado == 'PARCIAL') Insignia('Recibida en parte', color: Colors.orange.shade800),
                          ]),
                        ),
                    ],
                  ),
                  trailing: const Icon(Icons.chevron_right),
                  onTap: () => _abrir(orden),
                ),
            ],
          );
        },
      ),
    );
  }
}

/// Lo que se va a recibir de una línea: cantidad, y lote y vencimiento si el artículo se controla por lote.
class _Recibido {
  _Recibido(this.cantidad, this.lote, this.vence);

  final double cantidad;
  final String lote;
  final DateTime? vence;
}

class RecibirOrdenPantalla extends StatefulWidget {
  const RecibirOrdenPantalla({super.key, required this.orden});

  final OrdenCompra orden;

  @override
  State<RecibirOrdenPantalla> createState() => _RecibirOrdenPantallaState();
}

class _RecibirOrdenPantallaState extends State<RecibirOrdenPantalla> {
  final _recibidos = <int, _Recibido>{};
  final _observaciones = TextEditingController();
  List<({int id, String nombre})>? _almacenes;
  String? _errorAlmacenes;
  int? _almacen;
  bool _guardando = false;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => _cargarAlmacenes());
  }

  @override
  void dispose() {
    _observaciones.dispose();
    super.dispose();
  }

  Future<void> _cargarAlmacenes() async {
    setState(() => _errorAlmacenes = null);
    try {
      final datos = await SesionAlcance.leer(context).api.get('/api/compras/opciones') as Map<String, dynamic>;
      final almacenes = ((datos['almacenes'] as List?) ?? const [])
          .map((a) => (id: (a as Map<String, dynamic>)['id'] as int, nombre: (a['nombre'] ?? '').toString()))
          .toList();
      if (!mounted) return;
      setState(() {
        _almacenes = almacenes;
        _almacen ??= almacenes.length == 1 ? almacenes.first.id : null;
      });
    } on ApiError catch (e) {
      if (mounted) setState(() => _errorAlmacenes = e.mensaje);
    }
  }

  Future<void> _escanear({required bool conCamara}) async {
    final codigo = conCamara ? await escanearCodigo(context) : await pedirCodigoManual(context);
    if (codigo == null || !mounted) return;
    final linea = widget.orden.lineaDe(codigo, anotadas: _recibidos.keys.toSet());
    if (linea == null) {
      HapticFeedback.heavyImpact();
      final yaRecibido = widget.orden.lineas.any((l) => l.codigo.toUpperCase() == codigo.trim().toUpperCase());
      avisar(
        context,
        yaRecibido
            ? 'El artículo $codigo ya se recibió completo en esta orden.'
            : 'El artículo $codigo no está en la orden ${widget.orden.codigo}.',
        error: true,
      );
      return;
    }
    HapticFeedback.selectionClick();
    await _editar(linea);
  }

  Future<void> _editar(LineaOrdenCompra linea) async {
    final resultado = await showModalBottomSheet<_Recibido?>(
      context: context,
      isScrollControlled: true,
      showDragHandle: true,
      builder: (_) => _HojaRecepcion(
        linea: linea,
        actual: _recibidos[linea.id],
        paraElDia: widget.orden.repetido(linea) ? linea.fechaRequerida : null,
      ),
    );
    if (resultado == null || !mounted) return;
    setState(() {
      if (resultado.cantidad <= 0) {
        _recibidos.remove(linea.id);
      } else {
        _recibidos[linea.id] = resultado;
      }
    });
  }

  /// Marca todo lo pendiente de los artículos sin lote que aún no se anotaron (lo ya anotado se respeta);
  /// los que llevan lote se confirman uno por uno.
  void _recibirTodo() {
    var conLote = 0;
    setState(() {
      for (final linea in widget.orden.pendientes) {
        if (_recibidos.containsKey(linea.id)) continue;
        if (linea.controlaLote) {
          conLote++;
          continue;
        }
        _recibidos[linea.id] = _Recibido(linea.pendiente, '', null);
      }
    });
    if (conLote > 0) {
      avisar(context, 'Falta indicar el lote de ${contar(conLote, 'artículo')}: tócalos o escanéalos.');
    }
  }

  Future<void> _registrar() async {
    if (_almacen == null) {
      avisar(context, 'Elige el almacén que recibe.', error: true);
      return;
    }
    if (_recibidos.isEmpty) {
      avisar(context, 'Escanea o toca al menos un artículo recibido.', error: true);
      return;
    }
    String dos(int n) => n.toString().padLeft(2, '0');
    String? iso(DateTime? f) => f == null ? null : '${f.year}-${dos(f.month)}-${dos(f.day)}';
    final api = SesionAlcance.leer(context).api;
    setState(() => _guardando = true);
    try {
      final respuesta = await api.post('/api/compras/ordenes/${widget.orden.id}/recepciones', {
        'almacenId': _almacen,
        'observaciones': _observaciones.text.trim().isEmpty ? null : _observaciones.text.trim(),
        'lineas': [
          for (final e in _recibidos.entries)
            {
              'lineaId': e.key,
              'cantidad': e.value.cantidad,
              'lote': e.value.lote.trim().isEmpty ? null : e.value.lote.trim().toUpperCase(),
              'fechaVencimiento': iso(e.value.vence),
            },
        ],
      }) as Map<String, dynamic>;
      if (!mounted) return;
      HapticFeedback.mediumImpact();
      final recepciones = (respuesta['recepciones'] as List?) ?? const [];
      final codigo = recepciones.isEmpty ? '' : ' ${(recepciones.last as Map<String, dynamic>)['codigo']}';
      final estado = (respuesta['orden'] as Map<String, dynamic>?)?['estado'];
      avisar(
        context,
        estado == 'RECIBIDA'
            ? 'Recepción$codigo registrada. La orden ${widget.orden.codigo} quedó recibida completa.'
            : 'Recepción$codigo registrada. La orden sigue abierta por lo que falta.',
      );
      Navigator.of(context).pop(true);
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
    final orden = widget.orden;
    final almacenes = _almacenes;
    final pendientes = orden.pendientes;
    // Volver con artículos anotados sin registrar los perdería: se pregunta antes.
    return PopScope(
      canPop: _recibidos.isEmpty || _guardando,
      onPopInvokedWithResult: (salio, _) async {
        if (salio) return;
        final descartar = await confirmar(
          context,
          titulo: 'Descartar lo anotado',
          mensaje: 'Anotaste ${contar(_recibidos.length, 'artículo')} y todavía no registraste la recepción. '
              'Si sales, se pierde lo anotado.',
          accion: 'Descartar',
          destructiva: true,
        );
        if (descartar && mounted) Navigator.of(this.context).pop();
      },
      child: _pantalla(context, tema, orden, almacenes, pendientes),
    );
  }

  Widget _pantalla(BuildContext context, ThemeData tema, OrdenCompra orden,
      List<({int id, String nombre})>? almacenes, List<LineaOrdenCompra> pendientes) {
    return Scaffold(
      appBar: AppBar(title: Text(orden.codigo)),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
        children: [
          Text(orden.proveedor, style: tema.textTheme.titleLarge),
          const SizedBox(height: 4),
          Text('Entrega prevista el ${formatoFecha(orden.fechaEntrega)}'
              '${orden.atrasada ? ' (atrasada)' : ''}'),
          const SizedBox(height: 16),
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
          else
            DropdownButtonFormField<int>(
              initialValue: _almacen,
              decoration: const InputDecoration(labelText: 'Almacén que recibe'),
              items: [for (final a in almacenes) DropdownMenuItem(value: a.id, child: Text(a.nombre))],
              onChanged: _guardando ? null : (valor) => setState(() => _almacen = valor),
            ),
          const SizedBox(height: 16),
          Row(
            children: [
              Expanded(
                child: FilledButton.icon(
                  onPressed: _guardando ? null : () => _escanear(conCamara: true),
                  icon: const Icon(Icons.qr_code_scanner),
                  label: const Text('Escanear'),
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: OutlinedButton.icon(
                  onPressed: _guardando ? null : () => _escanear(conCamara: false),
                  icon: const Icon(Icons.keyboard_outlined),
                  label: const Text('Escribir'),
                ),
              ),
            ],
          ),
          const SizedBox(height: 20),
          Row(
            children: [
              Expanded(child: Text('Por recibir', style: tema.textTheme.titleMedium)),
              TextButton(
                onPressed: _guardando || pendientes.isEmpty ? null : _recibirTodo,
                child: const Text('Recibir todo'),
              ),
            ],
          ),
          Card(
            child: Column(
              children: [
                if (pendientes.isEmpty) const ListTile(title: Text('No queda nada por recibir.')),
                for (final linea in pendientes) _filaLinea(context, linea),
              ],
            ),
          ),
          const SizedBox(height: 16),
          TextField(
            controller: _observaciones,
            maxLength: 500,
            textCapitalization: TextCapitalization.sentences,
            decoration: const InputDecoration(labelText: 'Observaciones (opcional)', hintText: 'Ej.: 2 tablones astillados'),
          ),
          const SizedBox(height: 8),
          FilledButton.icon(
            onPressed: _guardando || almacenes == null || almacenes.isEmpty ? null : _registrar,
            icon: _guardando
                ? const SizedBox.square(dimension: 18, child: CircularProgressIndicator(strokeWidth: 2))
                : const Icon(Icons.check),
            label: Text(_recibidos.isEmpty
                ? 'Registrar recepción'
                : 'Registrar recepción (${contar(_recibidos.length, 'artículo')})'),
          ),
        ],
      ),
    );
  }

  Widget _filaLinea(BuildContext context, LineaOrdenCompra linea) {
    final tema = Theme.of(context);
    final recibido = _recibidos[linea.id];
    final detalle = StringBuffer('${linea.codigo} · pendiente ${formatoCantidad(linea.pendiente)} ${linea.unidad}');
    // El MRP pide el mismo artículo en varias semanas: sin la fecha, las líneas se verían iguales.
    if (widget.orden.repetido(linea) && linea.fechaRequerida != null) {
      detalle.write('\nPara el ${formatoFecha(linea.fechaRequerida)}');
    }
    if (recibido != null) {
      detalle.write('\nRecibes ${formatoCantidad(recibido.cantidad)} ${linea.unidad}');
      if (recibido.lote.isNotEmpty) detalle.write(' · lote ${recibido.lote.toUpperCase()}');
      if (recibido.vence != null) detalle.write(' · vence ${formatoFecha(recibido.vence)}');
    } else if (linea.controlaLote) {
      detalle.write('\nSe controla por lote');
    }
    return ListTile(
      isThreeLine: detalle.toString().contains('\n'),
      leading: Icon(
        recibido != null ? Icons.check_circle : Icons.radio_button_unchecked,
        color: recibido != null ? Colors.green.shade700 : tema.colorScheme.outline,
      ),
      title: Text(linea.descripcion),
      subtitle: Text(detalle.toString()),
      trailing: const Icon(Icons.edit_outlined),
      onTap: _guardando ? null : () => _editar(linea),
    );
  }
}

/// Cantidad recibida de un artículo, con lote y vencimiento si se controla por lote.
class _HojaRecepcion extends StatefulWidget {
  const _HojaRecepcion({required this.linea, this.actual, this.paraElDia});

  final LineaOrdenCompra linea;
  final _Recibido? actual;

  /// Solo cuando el artículo va en varias líneas de la orden: para cuál de ellas es esta recepción.
  final DateTime? paraElDia;

  @override
  State<_HojaRecepcion> createState() => _HojaRecepcionState();
}

class _HojaRecepcionState extends State<_HojaRecepcion> {
  final _formulario = GlobalKey<FormState>();
  late final TextEditingController _cantidad;
  late final TextEditingController _lote;
  DateTime? _vence;

  @override
  void initState() {
    super.initState();
    _cantidad = TextEditingController(text: cantidadEditable(widget.actual?.cantidad ?? widget.linea.pendiente));
    _lote = TextEditingController(text: widget.actual?.lote ?? '');
    _vence = widget.actual?.vence;
  }

  @override
  void dispose() {
    _cantidad.dispose();
    _lote.dispose();
    super.dispose();
  }

  double? _leer(String? texto) => double.tryParse((texto ?? '').trim().replaceAll(',', '.'));

  Future<void> _elegirVence() async {
    final hoy = DateTime.now();
    final fecha = await showDatePicker(
      context: context,
      initialDate: _vence ?? hoy.add(const Duration(days: 180)),
      firstDate: DateTime(hoy.year, hoy.month, hoy.day),
      lastDate: hoy.add(const Duration(days: 3650)),
      helpText: 'Fecha de vencimiento',
    );
    if (fecha != null) setState(() => _vence = fecha);
  }

  void _aceptar() {
    if (!_formulario.currentState!.validate()) return;
    Navigator.of(context).pop(_Recibido(_leer(_cantidad.text)!, _lote.text.trim(), _vence));
  }

  @override
  Widget build(BuildContext context) {
    final tema = Theme.of(context);
    final linea = widget.linea;
    return Padding(
      padding: EdgeInsets.fromLTRB(16, 0, 16, 16 + MediaQuery.viewInsetsOf(context).bottom),
      child: Form(
        key: _formulario,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text(linea.descripcion, style: tema.textTheme.titleMedium),
            Text('${linea.codigo} · pedido ${formatoCantidad(linea.cantidad)} ${linea.unidad} · ya recibido '
                '${formatoCantidad(linea.recibida)} ${linea.unidad}'
                '${widget.paraElDia != null ? '\nLínea para el ${formatoFecha(widget.paraElDia)}' : ''}'),
            const SizedBox(height: 16),
            TextFormField(
              controller: _cantidad,
              autofocus: !linea.controlaLote,
              keyboardType: const TextInputType.numberWithOptions(decimal: true),
              decoration: InputDecoration(labelText: 'Cantidad recibida', suffixText: linea.unidad),
              validator: (texto) {
                final cantidad = _leer(texto);
                if (cantidad == null || cantidad < 0) return 'Escribe la cantidad que llegó';
                if (cantidad > linea.pendiente) {
                  return 'Supera lo pendiente (${formatoCantidad(linea.pendiente)})';
                }
                return null;
              },
            ),
            if (linea.controlaLote) ...[
              const SizedBox(height: 12),
              TextFormField(
                controller: _lote,
                autofocus: true,
                maxLength: 60,
                textCapitalization: TextCapitalization.characters,
                decoration: const InputDecoration(labelText: 'Lote', hintText: 'El que trae la etiqueta del proveedor'),
                validator: (texto) =>
                    (_leer(_cantidad.text) ?? 0) > 0 && (texto ?? '').trim().isEmpty ? 'Escribe el lote' : null,
              ),
              OutlinedButton.icon(
                onPressed: _elegirVence,
                icon: const Icon(Icons.event_outlined),
                label: Text(_vence == null ? 'Fecha de vencimiento (opcional)' : 'Vence el ${formatoFecha(_vence)}'),
              ),
            ],
            const SizedBox(height: 16),
            FilledButton(onPressed: _aceptar, child: const Text('Anotar')),
          ],
        ),
      ),
    );
  }
}
