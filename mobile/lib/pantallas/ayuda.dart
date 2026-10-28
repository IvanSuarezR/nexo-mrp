import 'package:flutter/material.dart';

import '../guia.dart';
import '../modulos.dart';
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

/// Un mensaje de la conversación: la pregunta del usuario o la respuesta de la guía.
class _Mensaje {
  const _Mensaje.pregunta(this.texto)
      : tema = null,
        otros = const [],
        sugerencias = const [],
        delUsuario = true;

  const _Mensaje.respuesta({this.texto, this.tema, this.otros = const [], this.sugerencias = const []})
      : delUsuario = false;

  final String? texto;
  final TemaGuia? tema;
  final List<TemaGuia> otros;
  final List<String> sugerencias;
  final bool delUsuario;
}

/// Guía de ayuda: responde "¿cómo hago…?" con los pasos del manual de usuario, solo sobre lo que
/// el usuario puede hacer según sus roles y el plan de su empresa.
class AyudaPantalla extends StatefulWidget {
  const AyudaPantalla({super.key});

  @override
  State<AyudaPantalla> createState() => _AyudaPantallaState();
}

class _AyudaPantallaState extends State<AyudaPantalla> {
  final _pregunta = TextEditingController();
  final _desplazamiento = ScrollController();
  final _mensajes = <_Mensaje>[];
  Guia? _guia;
  String? _error;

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
      final nombre = _usuario.nombre.split(' ').first;
      setState(() {
        _guia = guia;
        _mensajes.add(_Mensaje.respuesta(
          texto: 'Hola${nombre.isEmpty ? '' : ', $nombre'}. Pregúntame cómo hacer algo en NexoMRP y te doy '
              'los pasos. Por ejemplo:',
          sugerencias: _sugerencias(guia),
        ));
      });
    } catch (_) {
      if (mounted) setState(() => _error = 'No se pudo abrir la guía. Vuelve a intentarlo.');
    }
  }

  List<String> _sugerencias(Guia guia) => guia.sugerencias(_usuario);

  void _preguntar([String? texto]) {
    final guia = _guia;
    final pregunta = (texto ?? _pregunta.text).trim();
    if (guia == null || pregunta.isEmpty) return;
    _pregunta.clear();
    final temas = guia.buscar(pregunta, _usuario);
    _agregar([
      _Mensaje.pregunta(pregunta),
      if (temas.isEmpty)
        _Mensaje.respuesta(
          texto: 'No encontré una respuesta para eso. Prueba con otras palabras o elige un tema:',
          sugerencias: _sugerencias(guia),
        )
      else
        _Mensaje.respuesta(tema: temas.first, otros: temas.skip(1).toList()),
    ]);
  }

  void _mostrar(TemaGuia tema) => _agregar([_Mensaje.pregunta(tema.titulo), _Mensaje.respuesta(tema: tema)]);

  void _agregar(List<_Mensaje> nuevos) {
    setState(() => _mensajes.addAll(nuevos));
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (_desplazamiento.hasClients) {
        _desplazamiento.animateTo(_desplazamiento.position.maxScrollExtent,
            duration: const Duration(milliseconds: 250), curve: Curves.easeOut);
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
    return Scaffold(
      appBar: AppBar(
        title: const Text('Ayuda'),
        actions: [
          IconButton(tooltip: 'Todos los temas', icon: const Icon(Icons.list_alt), onPressed: _verTodos),
        ],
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
                        itemCount: _mensajes.length,
                        itemBuilder: (context, i) => _Burbuja(
                          mensaje: _mensajes[i],
                          usuario: _usuario,
                          alPreguntar: _preguntar,
                          alElegir: _mostrar,
                        ),
                      ),
                    ),
                    SafeArea(
                      top: false,
                      child: Padding(
                        padding: const EdgeInsets.fromLTRB(12, 4, 12, 12),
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
                              onPressed: _preguntar,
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
            color: esquema.primaryContainer,
            borderRadius: BorderRadius.circular(16),
          ),
          child: Text(mensaje.texto!, style: TextStyle(color: esquema.onPrimaryContainer)),
        ),
      );
    }
    final tema = mensaje.tema;
    return Padding(
      padding: const EdgeInsets.only(right: 24, bottom: 12),
      child: Card(
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              if (mensaje.texto != null) Text(mensaje.texto!),
              if (tema != null) _RespuestaTema(tema: tema, usuario: usuario),
              if (mensaje.sugerencias.isNotEmpty) ...[
                const SizedBox(height: 10),
                Wrap(
                  spacing: 8,
                  runSpacing: 8,
                  children: [
                    for (final sugerencia in mensaje.sugerencias)
                      ActionChip(label: Text(sugerencia), onPressed: () => alPreguntar(sugerencia)),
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
                    for (final otro in mensaje.otros) ActionChip(label: Text(otro.titulo), onPressed: () => alElegir(otro)),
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

  /// Los pasos marcan los nombres de botones y opciones entre ** **: se muestran en negrita.
  static InlineSpan _conNegritas(String texto) {
    final partes = texto.split('**');
    return TextSpan(children: [
      for (var i = 0; i < partes.length; i++)
        TextSpan(text: partes[i], style: i.isOdd ? const TextStyle(fontWeight: FontWeight.w700) : null),
    ]);
  }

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
                  child: Text(tema.vinetas ? '•' : '${i + 1}.', style: estilo.bodyMedium?.copyWith(color: esquema.primary)),
                ),
                Expanded(child: Text.rich(_conNegritas(tema.pasos[i]), style: estilo.bodyMedium)),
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
