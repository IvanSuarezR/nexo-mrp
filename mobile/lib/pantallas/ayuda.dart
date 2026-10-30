import 'package:flutter/material.dart';

import '../guia.dart';
import '../modulos.dart';
import '../servicios/api.dart';
import '../servicios/sesion.dart';
import '../widgets/comunes.dart';
import 'formularios.dart';

/// Pantalla de la app a la que lleva una respuesta de la guía.
class DestinoGuia {
  const DestinoGuia(this.titulo, this.pantalla);

  final String titulo;
  final Widget Function() pantalla;
}

/// Pantalla de la guía con ese identificador, si el usuario puede abrirla.
DestinoGuia? destinoGuia(String? id, Usuario usuario) {
  switch (id) {
    case null:
      return null;
    case 'nuevo-articulo':
      return usuario.tieneModulo('CATALOGO') && usuario.tienePermiso('ARTICULOS_CREAR')
          ? DestinoGuia('Nuevo artículo', () => const NuevoArticuloPantalla())
          : null;
    case 'nuevo-pedido':
      return usuario.tieneModulo('DEMANDA_PEDIDOS') && usuario.tienePermiso('PEDIDOS_CREAR')
          ? DestinoGuia('Nuevo pedido', () => const NuevoPedidoPantalla())
          : null;
  }
  for (final modulo in modulosMoviles) {
    if (modulo.id == id && modulo.visiblePara(usuario)) return DestinoGuia(modulo.titulo, modulo.pantalla);
  }
  return null;
}

/// Por qué la persona no puede hacer una tarea, en palabras (como en la web).
String textoBloqueo(String motivo) => switch (motivo) {
  'NIVEL' => 'No disponible para tu nivel',
  'PERMISO' => 'Tu rol no tiene este permiso',
  'PLAN' => 'No incluido en tu plan',
  _ => 'No disponible con tu rol o tu plan',
};

/// Un mensaje de la conversación: la pregunta del usuario o la respuesta de la guía.
class _Mensaje {
  const _Mensaje.pregunta(this.texto)
    : tema = null,
      otros = const [],
      sugerencias = const [],
      conIa = false,
      bloqueo = null,
      destino = null,
      delUsuario = true;

  const _Mensaje.respuesta({
    this.texto,
    this.tema,
    this.otros = const [],
    this.sugerencias = const [],
    this.conIa = false,
    this.bloqueo,
    this.destino,
  }) : delUsuario = false;

  final String? texto;
  final TemaGuia? tema;
  final List<TemaGuia> otros;
  final List<String> sugerencias;

  /// La respuesta la redactó el modelo de lenguaje del servidor sobre los temas del manual.
  final bool conIa;

  /// La tarea existe pero la persona no puede hacerla: NIVEL, PERMISO o PLAN.
  final String? bloqueo;

  bool get bloqueado => bloqueo != null;

  /// Pantalla de la app que abre el botón de una respuesta redactada.
  final String? destino;
  final bool delUsuario;

  /// Turno para la memoria de la conversación que se envía al servidor.
  Map<String, String> get turno => {
    'rol': delUsuario ? 'persona' : 'asistente',
    'texto': texto ?? (tema == null ? '' : '${tema!.titulo}: ${tema!.pasos.join(' ')}'),
  };
}

/// Ayuda: responde "¿cómo hago…?" con los pasos del manual de usuario, solo sobre lo que el usuario
/// puede hacer según sus roles y el plan de su empresa. Con conexión pregunta al asistente del servidor
/// (con un modelo de lenguaje, si está configurado); sin conexión responde la guía local.
class AyudaPantalla extends StatefulWidget {
  const AyudaPantalla({super.key, this.enPestana = false});

  /// Dentro de la barra inferior del inicio (sin flecha de volver).
  final bool enPestana;

  @override
  State<AyudaPantalla> createState() => _AyudaPantallaState();
}

class _AyudaPantallaState extends State<AyudaPantalla> {
  final _pregunta = TextEditingController();
  final _desplazamiento = ScrollController();
  final _mensajes = <_Mensaje>[];
  Guia? _guia;
  String? _error;
  bool _pensando = false;

  Usuario get _usuario => SesionAlcance.leer(context).usuario!;

  @override
  void initState() {
    super.initState();
    _cargar();
  }

  @override
  void dispose() {
    _pregunta.dispose();
    _desplazamiento.dispose();
    super.dispose();
  }

  Future<void> _cargar() async {
    try {
      final guia = await Guia.cargar();
      if (!mounted) return;
      final nombre = _usuario.primerNombre;
      setState(() {
        _guia = guia;
        _mensajes.add(
          _Mensaje.respuesta(
            texto:
                'Hola${nombre.isEmpty ? '' : ', $nombre'}. Pregúntame cómo hacer algo en NexoMRP y te doy '
                'los pasos. Por ejemplo:',
            sugerencias: _sugerencias(guia),
          ),
        );
      });
    } catch (_) {
      if (mounted) setState(() => _error = 'No se pudo abrir la guía. Vuelve a intentarlo.');
    }
  }

  List<String> _sugerencias(Guia guia) => guia.sugerencias(_usuario);

  Future<void> _preguntar([String? texto]) async {
    final guia = _guia;
    final pregunta = (texto ?? _pregunta.text).trim();
    if (guia == null || pregunta.isEmpty || _pensando) return;
    _pregunta.clear();
    final historial = _mensajes.skip(1).map((m) => m.turno).toList();
    _agregar([_Mensaje.pregunta(pregunta)]);
    setState(() => _pensando = true);
    _Mensaje respuesta;
    try {
      respuesta = await _preguntarAlServidor(pregunta, historial, guia);
    } on ApiError catch (e) {
      if (e.sinSesion) {
        if (mounted) SesionAlcance.leer(context).cerrar();
        return;
      }
      respuesta = _respuestaLocal(pregunta, guia);
    } catch (_) {
      respuesta = _respuestaLocal(pregunta, guia);
    }
    if (!mounted) return;
    setState(() => _pensando = false);
    _agregar([respuesta]);
  }

  Future<_Mensaje> _preguntarAlServidor(String pregunta, List<Map<String, String>> historial, Guia guia) async {
    final datos = await SesionAlcance.leer(context).api.post('/api/ayuda/preguntar', {
      'pregunta': pregunta,
      'canal': 'movil',
      'historial': historial.length > 6 ? historial.sublist(historial.length - 6) : historial,
    }) as Map<String, dynamic>;
    final temas = ((datos['temas'] as List?) ?? const []).cast<Map<String, dynamic>>();
    final sugerencias = ((datos['sugerencias'] as List?) ?? const []).map((s) => s.toString()).toList();
    final bloqueado = datos['bloqueado'] as Map<String, dynamic>?;
    final conIa = datos['motor'] == 'IA';
    final primero = temas.isEmpty ? null : guia.temas.where((t) => t.id == temas.first['id']).firstOrNull;
    // Sin IA, los pasos del manual se muestran con su formato de siempre.
    if (!conIa && primero != null && bloqueado == null) {
      return _Mensaje.respuesta(tema: primero, sugerencias: sugerencias.take(2).toList());
    }
    return _Mensaje.respuesta(
      texto: (datos['respuesta'] ?? '').toString(),
      conIa: conIa,
      bloqueo: bloqueado == null ? null : (bloqueado['motivo'] ?? '').toString(),
      destino: temas.isEmpty ? null : temas.first['pantalla']?.toString(),
      sugerencias: sugerencias.take(3).toList(),
    );
  }

  _Mensaje _respuestaLocal(String pregunta, Guia guia) {
    final temas = guia.buscar(pregunta, _usuario);
    return temas.isEmpty
        ? _Mensaje.respuesta(
            texto: 'No encontré una respuesta para eso. Prueba con otras palabras o elige un tema:',
            sugerencias: _sugerencias(guia),
          )
        : _Mensaje.respuesta(tema: temas.first, otros: temas.skip(1).toList());
  }

  void _mostrar(TemaGuia tema) => _agregar([_Mensaje.pregunta(tema.titulo), _Mensaje.respuesta(tema: tema)]);

  void _agregar(List<_Mensaje> nuevos) {
    setState(() => _mensajes.addAll(nuevos));
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (_desplazamiento.hasClients) {
        _desplazamiento.animateTo(
          _desplazamiento.position.maxScrollExtent,
          duration: const Duration(milliseconds: 250),
          curve: Curves.easeOut,
        );
      }
    });
  }

  Future<void> _verTodos() async {
    final guia = _guia;
    if (guia == null) return;
    final elegido = await showModalBottomSheet<TemaGuia>(
      context: context,
      showDragHandle: true,
      isScrollControlled: true,
      builder: (context) => SafeArea(
        child: ConstrainedBox(
          constraints: BoxConstraints(maxHeight: MediaQuery.sizeOf(context).height * 0.75),
          child: ListView(
            shrinkWrap: true,
            children: [
              for (final tema in guia.disponibles(_usuario))
                ListTile(
                  leading: Icon(tema.enLaWeb ? Icons.computer_outlined : Icons.smartphone_outlined),
                  title: Text(tema.titulo),
                  subtitle: Text(tema.enLaWeb ? 'En la web' : 'En la app'),
                  onTap: () => Navigator.of(context).pop(tema),
                ),
            ],
          ),
        ),
      ),
    );
    if (elegido != null) _mostrar(elegido);
  }

  @override
  Widget build(BuildContext context) {
    final esquema = Theme.of(context).colorScheme;
    return Scaffold(
      appBar: AppBar(
        automaticallyImplyLeading: !widget.enPestana,
        title: const Text('Ayuda'),
        actions: [IconButton(tooltip: 'Todos los temas', icon: const Icon(Icons.list_alt), onPressed: _verTodos)],
      ),
      body: _error != null
          ? MensajeEstado(icono: Icons.help_outline, titulo: _error!)
          : _guia == null
          ? const Center(child: CircularProgressIndicator())
          : Column(
              children: [
                Expanded(
                  child: ListView.builder(
                    controller: _desplazamiento,
                    padding: const EdgeInsets.fromLTRB(12, 12, 12, 24),
                    itemCount: _mensajes.length + (_pensando ? 1 : 0),
                    itemBuilder: (context, i) => i == _mensajes.length
                        ? const _Escribiendo()
                        : _Burbuja(
                            mensaje: _mensajes[i],
                            usuario: _usuario,
                            alPreguntar: _preguntar,
                            alElegir: _mostrar,
                          ),
                  ),
                ),
                SafeArea(
                  top: false,
                  child: Container(
                    padding: const EdgeInsets.fromLTRB(12, 8, 12, 12),
                    decoration: BoxDecoration(
                      color: esquema.surface,
                      border: Border(top: BorderSide(color: esquema.outlineVariant)),
                    ),
                    child: Row(
                      children: [
                        Expanded(
                          child: TextField(
                            controller: _pregunta,
                            // Sin corrector: cambia términos como MRP o kárdex, y la guía ya
                            // tolera tildes, mayúsculas y variantes de cada palabra.
                            autocorrect: false,
                            enableSuggestions: false,
                            textInputAction: TextInputAction.send,
                            textCapitalization: TextCapitalization.sentences,
                            decoration: const InputDecoration(hintText: 'Escribe tu pregunta'),
                            onSubmitted: (_) => _preguntar(),
                          ),
                        ),
                        const SizedBox(width: 8),
                        IconButton.filled(
                          tooltip: 'Preguntar',
                          icon: const Icon(Icons.send),
                          onPressed: _pensando ? null : _preguntar,
                          style: IconButton.styleFrom(minimumSize: const Size(48, 48)),
                        ),
                      ],
                    ),
                  ),
                ),
              ],
            ),
    );
  }
}

/// Indicador mientras el asistente responde.
class _Escribiendo extends StatelessWidget {
  const _Escribiendo();

  @override
  Widget build(BuildContext context) {
    final esquema = Theme.of(context).colorScheme;
    return Align(
      alignment: Alignment.centerLeft,
      child: Container(
        margin: const EdgeInsets.only(bottom: 12),
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
        decoration: BoxDecoration(color: esquema.surfaceContainerHigh, borderRadius: BorderRadius.circular(16)),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            const SizedBox.square(dimension: 14, child: CircularProgressIndicator(strokeWidth: 2)),
            const SizedBox(width: 8),
            Text('Buscando en el manual…', style: TextStyle(color: esquema.onSurfaceVariant)),
          ],
        ),
      ),
    );
  }
}

/// Los textos marcan los nombres de botones y opciones entre ** **: se muestran en negrita.
InlineSpan conNegritas(String texto) {
  final partes = texto.split('**');
  return TextSpan(
    children: [
      for (var i = 0; i < partes.length; i++)
        TextSpan(
          text: partes[i],
          style: i.isOdd ? const TextStyle(fontWeight: FontWeight.w700) : null,
        ),
    ],
  );
}

class _Burbuja extends StatelessWidget {
  const _Burbuja({required this.mensaje, required this.usuario, required this.alPreguntar, required this.alElegir});

  final _Mensaje mensaje;
  final Usuario usuario;
  final void Function(String pregunta) alPreguntar;
  final void Function(TemaGuia tema) alElegir;

  @override
  Widget build(BuildContext context) {
    final esquema = Theme.of(context).colorScheme;
    if (mensaje.delUsuario) {
      return Align(
        alignment: Alignment.centerRight,
        child: Container(
          margin: const EdgeInsets.only(left: 48, bottom: 12),
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
          decoration: BoxDecoration(
            color: esquema.primary,
            borderRadius: const BorderRadius.only(
              topLeft: Radius.circular(18),
              topRight: Radius.circular(18),
              bottomLeft: Radius.circular(18),
              bottomRight: Radius.circular(4),
            ),
          ),
          child: Text(mensaje.texto!, style: TextStyle(color: esquema.onPrimary)),
        ),
      );
    }
    final tema = mensaje.tema;
    final destino = destinoGuia(mensaje.destino, usuario);
    return Padding(
      padding: const EdgeInsets.only(right: 24, bottom: 12),
      child: Card(
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              if (mensaje.conIa || mensaje.bloqueado)
                Padding(
                  padding: const EdgeInsets.only(bottom: 8),
                  child: Insignia(
                    mensaje.bloqueado ? textoBloqueo(mensaje.bloqueo!) : 'Respuesta con IA',
                    color: mensaje.bloqueado ? esquema.error : esquema.primary,
                  ),
                ),
              if (mensaje.texto != null) Text.rich(conNegritas(mensaje.texto!)),
              if (tema != null) _RespuestaTema(tema: tema, usuario: usuario),
              if (destino != null && tema == null) ...[
                const SizedBox(height: 10),
                FilledButton.tonalIcon(
                  onPressed: () =>
                      Navigator.of(context).push(MaterialPageRoute<void>(builder: (_) => destino.pantalla())),
                  icon: const Icon(Icons.open_in_new),
                  label: Text('Abrir ${destino.titulo}'),
                ),
              ],
              if (mensaje.sugerencias.isNotEmpty) ...[
                const SizedBox(height: 10),
                Wrap(
                  spacing: 8,
                  runSpacing: 8,
                  children: [
                    for (final sugerencia in mensaje.sugerencias)
                      _Sugerencia(texto: sugerencia, alTocar: () => alPreguntar(sugerencia)),
                  ],
                ),
              ],
              if (mensaje.otros.isNotEmpty) ...[
                const SizedBox(height: 12),
                Text('También puede servirte:', style: Theme.of(context).textTheme.labelLarge),
                const SizedBox(height: 6),
                Wrap(
                  spacing: 8,
                  runSpacing: 8,
                  children: [
                    for (final otro in mensaje.otros) _Sugerencia(texto: otro.titulo, alTocar: () => alElegir(otro)),
                  ],
                ),
              ],
            ],
          ),
        ),
      ),
    );
  }
}

class _RespuestaTema extends StatelessWidget {
  const _RespuestaTema({required this.tema, required this.usuario});

  final TemaGuia tema;
  final Usuario usuario;

  @override
  Widget build(BuildContext context) {
    final estilo = Theme.of(context).textTheme;
    final esquema = Theme.of(context).colorScheme;
    final destino = destinoGuia(tema.pantalla, usuario);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          children: [
            Expanded(child: Text(tema.titulo, style: estilo.titleMedium)),
            if (tema.enLaWeb) Insignia('En la web', color: esquema.tertiary),
          ],
        ),
        const SizedBox(height: 10),
        for (var i = 0; i < tema.pasos.length; i++)
          Padding(
            padding: const EdgeInsets.only(bottom: 8),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                SizedBox(
                  width: 26,
                  child: Text(
                    tema.vinetas ? '•' : '${i + 1}.',
                    style: estilo.bodyMedium?.copyWith(color: esquema.primary),
                  ),
                ),
                Expanded(child: Text.rich(conNegritas(tema.pasos[i]), style: estilo.bodyMedium)),
              ],
            ),
          ),
        if (destino != null) ...[
          const SizedBox(height: 4),
          FilledButton.tonalIcon(
            onPressed: () => Navigator.of(context).push(MaterialPageRoute<void>(builder: (_) => destino.pantalla())),
            icon: const Icon(Icons.open_in_new),
            label: Text('Abrir ${destino.titulo}'),
          ),
        ],
      ],
    );
  }
}

/// Pregunta sugerida. A diferencia de un Chip, el texto largo pasa a otra línea en vez de cortarse.
class _Sugerencia extends StatelessWidget {
  const _Sugerencia({required this.texto, required this.alTocar});

  final String texto;
  final VoidCallback alTocar;

  @override
  Widget build(BuildContext context) {
    final tema = Theme.of(context);
    final esquema = tema.colorScheme;
    final forma = RoundedRectangleBorder(
      borderRadius: BorderRadius.circular(20),
      side: BorderSide(color: esquema.outlineVariant),
    );
    return Semantics(
      button: true,
      child: Material(
        color: esquema.surfaceContainerHighest,
        shape: forma,
        child: InkWell(
          customBorder: forma,
          onTap: alTocar,
          // labelLarge mide 20 px de alto: con el relleno, el área táctil llega a 40 px.
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
            child: Text(texto, style: tema.textTheme.labelLarge),
          ),
        ),
      ),
    );
  }
}
