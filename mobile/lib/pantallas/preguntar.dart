import 'package:flutter/material.dart';

import '../servicios/api.dart';
import '../servicios/sesion.dart';
import '../widgets/comunes.dart';

const _ejemplos = [
  '¿Qué me falta comprar esta semana?',
  '¿Cuánto hay de barniz?',
  '¿Qué pedidos están atrasados?',
  '¿Cuánto vale el inventario?',
];

class _Respuesta {
  _Respuesta(this.pregunta, Map<String, dynamic> json)
      : mensaje = (json['mensajeTexto'] ?? '').toString(),
        filas = ((json['datos'] as List?) ?? const []).cast<Map<String, dynamic>>();

  final String pregunta;
  final String mensaje;
  final List<Map<String, dynamic>> filas;
}

/// Reportes en lenguaje natural: la persona pregunta como le preguntaría a su equipo. Para dictar, el
/// micrófono del teclado del teléfono ya escribe la pregunta.
class PreguntarPantalla extends StatefulWidget {
  const PreguntarPantalla({super.key});

  @override
  State<PreguntarPantalla> createState() => _PreguntarPantallaState();
}

class _PreguntarPantallaState extends State<PreguntarPantalla> {
  final _campo = TextEditingController();
  final _respuestas = <_Respuesta>[];
  bool _consultando = false;

  @override
  void dispose() {
    _campo.dispose();
    super.dispose();
  }

  Future<void> _preguntar([String? ejemplo]) async {
    final pregunta = (ejemplo ?? _campo.text).trim();
    if (pregunta.isEmpty || _consultando) return;
    setState(() => _consultando = true);
    try {
      final datos = await SesionAlcance.leer(context).api.post('/api/reportes/asistente-ia/consultar', {'pregunta': pregunta});
      if (!mounted) return;
      setState(() {
        _respuestas.insert(0, _Respuesta(pregunta, datos as Map<String, dynamic>));
        _campo.clear();
      });
    } on ApiError catch (e) {
      if (mounted) mostrarError(context, e);
    } finally {
      if (mounted) setState(() => _consultando = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Preguntar')),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
            child: Row(
              children: [
                Expanded(
                  child: TextField(
                    controller: _campo,
                    textInputAction: TextInputAction.send,
                    minLines: 1,
                    maxLines: 3,
                    onSubmitted: (_) => _preguntar(),
                    decoration: const InputDecoration(labelText: 'Tu pregunta', hintText: '¿Qué pedidos están atrasados?'),
                  ),
                ),
                const SizedBox(width: 8),
                IconButton.filled(
                  tooltip: 'Preguntar',
                  onPressed: _consultando ? null : _preguntar,
                  icon: _consultando
                      ? const SizedBox.square(dimension: 18, child: CircularProgressIndicator(strokeWidth: 2))
                      : const Icon(Icons.send),
                ),
              ],
            ),
          ),
          Expanded(
            child: _respuestas.isEmpty
                ? ListView(
                    padding: const EdgeInsets.all(16),
                    children: [
                      Text('Pregunta como le preguntarías a tu equipo. También puedes dictar con el micrófono del teclado.',
                          style: Theme.of(context).textTheme.bodyMedium),
                      const SizedBox(height: 12),
                      for (final ejemplo in _ejemplos)
                        Padding(
                          padding: const EdgeInsets.only(bottom: 8),
                          child: OutlinedButton(
                            onPressed: _consultando ? null : () => _preguntar(ejemplo),
                            child: Align(alignment: Alignment.centerLeft, child: Text(ejemplo)),
                          ),
                        ),
                    ],
                  )
                : ListView.builder(
                    padding: const EdgeInsets.fromLTRB(16, 0, 16, 24),
                    itemCount: _respuestas.length,
                    itemBuilder: (context, i) => _TarjetaRespuesta(respuesta: _respuestas[i]),
                  ),
          ),
        ],
      ),
    );
  }
}

class _TarjetaRespuesta extends StatelessWidget {
  const _TarjetaRespuesta({required this.respuesta});

  final _Respuesta respuesta;

  /// El servidor marca el énfasis con asteriscos; aquí se ve como texto normal.
  String get _mensaje => respuesta.mensaje.replaceAll('**', '').replaceAll("*'", "'").replaceAll("'*", "'");

  @override
  Widget build(BuildContext context) {
    final tema = Theme.of(context);
    return Card(
      margin: const EdgeInsets.only(bottom: 10),
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(respuesta.pregunta, style: tema.textTheme.labelLarge?.copyWith(color: tema.colorScheme.primary)),
            const SizedBox(height: 6),
            Text(_mensaje),
            for (final fila in respuesta.filas.take(10)) ...[
              const Divider(height: 18),
              for (final dato in fila.entries.where((d) => d.value != null && '${d.value}'.isNotEmpty).take(4))
                Padding(
                  padding: const EdgeInsets.only(bottom: 2),
                  child: Text.rich(TextSpan(children: [
                    TextSpan(text: '${dato.key}: ', style: tema.textTheme.bodySmall?.copyWith(color: tema.colorScheme.onSurfaceVariant)),
                    TextSpan(text: '${dato.value}', style: tema.textTheme.bodySmall),
                  ])),
                ),
            ],
            if (respuesta.filas.length > 10) ...[
              const SizedBox(height: 8),
              Text('Y ${respuesta.filas.length - 10} más. Míralos completos en Reportes de la web.', style: tema.textTheme.bodySmall),
            ],
          ],
        ),
      ),
    );
  }
}
