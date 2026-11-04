import 'package:flutter/material.dart';

import '../modelos.dart';
import '../servicios/api.dart';
import '../servicios/sesion.dart';
import '../widgets/comunes.dart';
import 'articulos.dart';
import 'escaner.dart';

String _fechaApi(DateTime fecha) =>
    '${fecha.year.toString().padLeft(4, '0')}-${fecha.month.toString().padLeft(2, '0')}-${fecha.day.toString().padLeft(2, '0')}';

/// Alta de un artículo. El código se puede escribir o leer de la etiqueta con la cámara.
class NuevoArticuloPantalla extends StatefulWidget {
  const NuevoArticuloPantalla({super.key, this.codigoInicial});

  final String? codigoInicial;

  @override
  State<NuevoArticuloPantalla> createState() => _NuevoArticuloPantallaState();
}

class _NuevoArticuloPantallaState extends State<NuevoArticuloPantalla> {
  static const _tipos = ['MATERIA_PRIMA', 'COMPONENTE', 'SUBENSAMBLE', 'PRODUCTO_TERMINADO'];

  final _formulario = GlobalKey<FormState>();
  late final _codigo = TextEditingController(text: widget.codigoInicial ?? '');
  final _descripcion = TextEditingController();
  final _plazo = TextEditingController(text: '0');
  String _tipo = 'MATERIA_PRIMA';
  String _origen = 'COMPRADO';
  List<UnidadMedida>? _unidades;
  int? _unidad;
  bool _guardando = false;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => _cargarUnidades());
  }

  @override
  void dispose() {
    _codigo.dispose();
    _descripcion.dispose();
    _plazo.dispose();
    super.dispose();
  }

  Future<void> _cargarUnidades() async {
    try {
      final datos = await SesionAlcance.leer(context).api.get('/api/unidades-medida') as List;
      if (!mounted) return;
      setState(() {
        _unidades = datos.map((u) => UnidadMedida.desdeJson(u as Map<String, dynamic>)).toList();
        _unidad = _unidades!.isEmpty ? null : _unidades!.first.id;
      });
    } on ApiError catch (e) {
      if (mounted) mostrarError(context, e);
    }
  }

  Future<void> _escanear() async {
    final codigo = await escanearCodigo(context);
    if (codigo != null && mounted) setState(() => _codigo.text = codigo);
  }

  void _elegirTipo(String tipo) => setState(() {
        _tipo = tipo;
        // Lo que se compra suele ser materia prima o componente; lo que se fabrica, el resto.
        _origen = tipo == 'MATERIA_PRIMA' || tipo == 'COMPONENTE' ? 'COMPRADO' : 'FABRICADO';
      });

  Future<void> _guardar() async {
    if (!_formulario.currentState!.validate() || _unidad == null) return;
    setState(() => _guardando = true);
    try {
      final creado = await SesionAlcance.leer(context).api.post('/api/articulos', {
        'codigo': _codigo.text.trim(),
        'descripcion': _descripcion.text.trim(),
        'tipo': _tipo,
        'origen': _origen,
        'idUnidad': _unidad,
        'leadTime': int.parse(_plazo.text.trim()),
      });
      if (!mounted) return;
      final articulo = Articulo.desdeJson(creado as Map<String, dynamic>);
      avisar(context, 'Artículo ${articulo.codigo} registrado.');
      Navigator.of(context).pop(articulo);
    } on ApiError catch (e) {
      if (mounted) mostrarError(context, e);
    } finally {
      if (mounted) setState(() => _guardando = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final unidades = _unidades;
    return Scaffold(
      appBar: AppBar(title: const Text('Nuevo artículo')),
      body: Form(
        key: _formulario,
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            TextFormField(
              controller: _codigo,
              autocorrect: false,
              enableSuggestions: false,
              maxLength: 50,
              decoration: InputDecoration(
                labelText: 'Código',
                suffixIcon: IconButton(
                  tooltip: 'Leer el código con la cámara',
                  icon: const Icon(Icons.qr_code_scanner),
                  onPressed: _escanear,
                ),
              ),
              validator: (v) => (v == null || v.trim().isEmpty) ? 'Escribe o escanea el código.' : null,
            ),
            const SizedBox(height: 8),
            TextFormField(
              controller: _descripcion,
              maxLength: 255,
              textCapitalization: TextCapitalization.sentences,
              decoration: const InputDecoration(labelText: 'Descripción'),
              validator: (v) => (v == null || v.trim().isEmpty) ? 'La descripción es obligatoria.' : null,
            ),
            const SizedBox(height: 8),
            DropdownButtonFormField<String>(
              initialValue: _tipo,
              decoration: const InputDecoration(labelText: 'Tipo'),
              items: [for (final t in _tipos) DropdownMenuItem(value: t, child: Text(etiqueta(t)))],
              onChanged: (t) => t == null ? null : _elegirTipo(t),
            ),
            const SizedBox(height: 16),
            SegmentedButton<String>(
              segments: const [
                ButtonSegment(value: 'COMPRADO', label: Text('Comprado'), icon: Icon(Icons.local_shipping_outlined)),
                ButtonSegment(value: 'FABRICADO', label: Text('Fabricado'), icon: Icon(Icons.precision_manufacturing_outlined)),
              ],
              selected: {_origen},
              onSelectionChanged: (s) => setState(() => _origen = s.first),
            ),
            const SizedBox(height: 16),
            if (unidades == null)
              const LinearProgressIndicator()
            else
              DropdownButtonFormField<int>(
                initialValue: _unidad,
                decoration: const InputDecoration(labelText: 'Unidad de medida'),
                items: [
                  for (final u in unidades) DropdownMenuItem(value: u.id, child: Text('${u.nombre} (${u.simbolo})')),
                ],
                onChanged: (u) => setState(() => _unidad = u),
                validator: (u) => u == null ? 'Elige la unidad.' : null,
              ),
            const SizedBox(height: 16),
            TextFormField(
              controller: _plazo,
              keyboardType: TextInputType.number,
              decoration: const InputDecoration(labelText: 'Plazo de entrega (días)'),
              validator: (v) {
                final dias = int.tryParse(v?.trim() ?? '');
                return dias == null || dias < 0 ? 'Indica los días, 0 o más.' : null;
              },
            ),
            const SizedBox(height: 24),
            FilledButton.icon(
              onPressed: _guardando || unidades == null ? null : _guardar,
              icon: _guardando
                  ? const SizedBox.square(dimension: 18, child: CircularProgressIndicator(strokeWidth: 2))
                  : const Icon(Icons.check),
              label: const Text('Registrar artículo'),
            ),
          ],
        ),
      ),
    );
  }
}

class _LineaBorrador {
  _LineaBorrador(this.articulo, this.cantidad);

  final Articulo articulo;
  double cantidad;
}

/// Alta de un pedido de cliente con sus artículos (buscados o escaneados).
class NuevoPedidoPantalla extends StatefulWidget {
  const NuevoPedidoPantalla({super.key});

  @override
  State<NuevoPedidoPantalla> createState() => _NuevoPedidoPantallaState();
}

class _NuevoPedidoPantallaState extends State<NuevoPedidoPantalla> {
  final _cliente = TextEditingController();
  final _lineas = <_LineaBorrador>[];
  DateTime _entrega = DateTime.now().add(const Duration(days: 7));
  bool _guardando = false;

  @override
  void dispose() {
    _cliente.dispose();
    super.dispose();
  }

  Future<void> _elegirFecha() async {
    final hoy = DateTime.now();
    final fecha = await showDatePicker(
      context: context,
      initialDate: _entrega,
      firstDate: DateTime(hoy.year, hoy.month, hoy.day),
      lastDate: hoy.add(const Duration(days: 730)),
      helpText: 'Fecha de entrega comprometida',
    );
    if (fecha != null) setState(() => _entrega = fecha);
  }

  Future<void> _agregar() async {
    final articulo = await elegirArticulo(context, tipo: 'PRODUCTO_TERMINADO');
    if (articulo == null || !mounted) return;
    final cantidad = await pedirCantidad(context, articulo: articulo);
    if (cantidad == null) return;
    setState(() {
      final existente = _lineas.where((l) => l.articulo.id == articulo.id).firstOrNull;
      if (existente != null) {
        existente.cantidad += cantidad;
      } else {
        _lineas.add(_LineaBorrador(articulo, cantidad));
      }
    });
  }

  Future<void> _editar(_LineaBorrador linea) async {
    final cantidad = await pedirCantidad(context, articulo: linea.articulo, inicial: linea.cantidad);
    if (cantidad != null) setState(() => linea.cantidad = cantidad);
  }

  bool get _listo => _cliente.text.trim().isNotEmpty && _lineas.isNotEmpty;

  Future<void> _guardar() async {
    setState(() => _guardando = true);
    try {
      final creado = await SesionAlcance.leer(context).api.post('/api/pedidos-clientes', {
        'cliente': _cliente.text.trim(),
        'fechaComprometida': _fechaApi(_entrega),
        'lineas': [
          for (final l in _lineas) {'idArticulo': l.articulo.id, 'cantidad': l.cantidad},
        ],
      }) as Map<String, dynamic>;
      if (!mounted) return;
      avisar(context, 'Pedido ${creado['codigoPedido'] ?? ''} registrado.');
      Navigator.of(context).pop(true);
    } on ApiError catch (e) {
      if (mounted) mostrarError(context, e);
    } finally {
      if (mounted) setState(() => _guardando = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final tema = Theme.of(context);
    return Scaffold(
      appBar: AppBar(title: const Text('Nuevo pedido')),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 16, 16, 96),
        children: [
          TextField(
            controller: _cliente,
            maxLength: 150,
            textCapitalization: TextCapitalization.words,
            decoration: const InputDecoration(labelText: 'Cliente'),
            onChanged: (_) => setState(() {}),
          ),
          Card(
            child: ListTile(
              leading: const Icon(Icons.event_outlined),
              title: const Text('Entrega comprometida'),
              subtitle: Text(formatoFecha(_entrega)),
              trailing: const Icon(Icons.edit_calendar_outlined),
              onTap: _elegirFecha,
            ),
          ),
          const SizedBox(height: 16),
          Row(
            children: [
              Expanded(child: Text('Artículos', style: tema.textTheme.titleMedium)),
              Text(contar(_lineas.length, 'línea'), style: tema.textTheme.bodySmall),
            ],
          ),
          const SizedBox(height: 8),
          if (_lineas.isEmpty)
            const Padding(
              padding: EdgeInsets.symmetric(vertical: 12),
              child: Text('Agrega al menos un producto terminado: búscalo o escanea su etiqueta.'),
            ),
          for (final linea in _lineas)
            Card(
              child: ListTile(
                title: Text(linea.articulo.descripcion),
                subtitle: Text(linea.articulo.codigo),
                onTap: () => _editar(linea),
                trailing: Row(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Text('${formatoCantidad(linea.cantidad)} ${linea.articulo.unidad}', style: tema.textTheme.titleSmall),
                    IconButton(
                      tooltip: 'Quitar',
                      icon: const Icon(Icons.close),
                      onPressed: () => setState(() => _lineas.remove(linea)),
                    ),
                  ],
                ),
              ),
            ),
          const SizedBox(height: 8),
          OutlinedButton.icon(onPressed: _agregar, icon: const Icon(Icons.add), label: const Text('Agregar artículo')),
        ],
      ),
      bottomNavigationBar: SafeArea(
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: FilledButton.icon(
            onPressed: _listo && !_guardando ? _guardar : null,
            icon: _guardando
                ? const SizedBox.square(dimension: 18, child: CircularProgressIndicator(strokeWidth: 2))
                : const Icon(Icons.check),
            label: const Text('Registrar pedido'),
          ),
        ),
      ),
    );
  }
}

/// Elige un artículo activo (opcionalmente de un tipo) buscándolo por texto o leyendo su código;
/// null si se cancela.
Future<Articulo?> elegirArticulo(BuildContext context, {String? tipo}) => showModalBottomSheet<Articulo>(
      context: context,
      isScrollControlled: true,
      showDragHandle: true,
      builder: (_) => _SelectorArticulo(tipo: tipo),
    );

class _SelectorArticulo extends StatefulWidget {
  const _SelectorArticulo({this.tipo});

  final String? tipo;

  @override
  State<_SelectorArticulo> createState() => _SelectorArticuloState();
}

class _SelectorArticuloState extends State<_SelectorArticulo> {
  String _filtro = '';

  Future<void> _escanear(List<Articulo> articulos) async {
    final codigo = await escanearCodigo(context);
    if (codigo == null || !mounted) return;
    final buscado = codigo.trim().toLowerCase();
    final articulo = articulos.where((a) => a.codigo.toLowerCase() == buscado).firstOrNull;
    if (articulo == null) {
      final requisito = widget.tipo == null ? 'activo' : 'activo de tipo ${etiqueta(widget.tipo!).toLowerCase()}';
      avisar(context, 'No hay ningún artículo $requisito con el código $codigo.', error: true);
    } else {
      Navigator.of(context).pop(articulo);
    }
  }

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      height: MediaQuery.sizeOf(context).height * 0.8,
      child: VistaRemota<List<Articulo>>(
        cargar: listarArticulos,
        construir: (context, todos) {
          final activos = todos.where((a) => a.activo && (widget.tipo == null || a.tipo == widget.tipo)).toList();
          final visibles = activos.where((a) => a.coincide(_filtro)).toList();
          return Column(
            children: [
              Padding(
                padding: const EdgeInsets.fromLTRB(16, 0, 16, 8),
                child: Row(
                  children: [
                    Expanded(
                      child: TextField(
                        autofocus: true,
                        autocorrect: false,
                        enableSuggestions: false,
                        decoration: const InputDecoration(prefixIcon: Icon(Icons.search), hintText: 'Código o descripción'),
                        onChanged: (t) => setState(() => _filtro = t),
                      ),
                    ),
                    const SizedBox(width: 8),
                    IconButton.filledTonal(
                      tooltip: 'Escanear',
                      onPressed: () => _escanear(activos),
                      icon: const Icon(Icons.qr_code_scanner),
                    ),
                  ],
                ),
              ),
              Expanded(
                child: visibles.isEmpty
                    ? const MensajeEstado(icono: Icons.search_off, titulo: 'Sin resultados')
                    : ListView.separated(
                        itemCount: visibles.length,
                        separatorBuilder: (_, _) => const Divider(height: 1),
                        itemBuilder: (context, i) => ListTile(
                          title: Text(visibles[i].descripcion),
                          subtitle: Text('${visibles[i].codigo} · ${visibles[i].unidad}'),
                          onTap: () => Navigator.of(context).pop(visibles[i]),
                        ),
                      ),
              ),
            ],
          );
        },
      ),
    );
  }
}

/// Pide una cantidad positiva (hasta 4 decimales); null si se cancela.
Future<double?> pedirCantidad(BuildContext context, {required Articulo articulo, double? inicial}) =>
    showDialog<double>(
      context: context,
      builder: (_) => _DialogoCantidad(articulo: articulo, inicial: inicial),
    );

class _DialogoCantidad extends StatefulWidget {
  const _DialogoCantidad({required this.articulo, this.inicial});

  final Articulo articulo;
  final double? inicial;

  @override
  State<_DialogoCantidad> createState() => _DialogoCantidadState();
}

class _DialogoCantidadState extends State<_DialogoCantidad> {
  late final _texto = TextEditingController(text: widget.inicial == null ? '' : cantidadEditable(widget.inicial!));

  double? get _valor {
    final v = double.tryParse(_texto.text.trim().replaceAll(',', '.'));
    return v != null && v > 0 && RegExp(r'^\d+([.,]\d{1,4})?$').hasMatch(_texto.text.trim()) ? v : null;
  }

  @override
  void dispose() {
    _texto.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return AlertDialog(
      title: Text(widget.articulo.descripcion),
      content: TextField(
        controller: _texto,
        autofocus: true,
        keyboardType: const TextInputType.numberWithOptions(decimal: true),
        decoration: InputDecoration(labelText: 'Cantidad', suffixText: widget.articulo.unidad),
        onChanged: (_) => setState(() {}),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: const Text('Volver')),
        FilledButton(onPressed: _valor == null ? null : () => Navigator.pop(context, _valor), child: const Text('Aceptar')),
      ],
    );
  }
}
