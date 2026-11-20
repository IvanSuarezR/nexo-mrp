import 'package:flutter/material.dart';

import '../servicios/api.dart';
import '../servicios/sesion.dart';

String formatoFecha(DateTime? fecha) {
  if (fecha == null) return '—';
  String dos(int n) => n.toString().padLeft(2, '0');
  return '${dos(fecha.day)}/${dos(fecha.month)}/${fecha.year}';
}

String formatoFechaHora(DateTime? fecha) {
  if (fecha == null) return '—';
  String dos(int n) => n.toString().padLeft(2, '0');
  return '${formatoFecha(fecha)} ${dos(fecha.hour)}:${dos(fecha.minute)}';
}

/// Cantidad para escribirla en un campo, sin ceros de más: 12, 12.5, 0.125.
String cantidadEditable(double cantidad) {
  if (cantidad == cantidad.roundToDouble()) return cantidad.toStringAsFixed(0);
  return cantidad.toStringAsFixed(4).replaceAll(RegExp(r'0+$'), '').replaceAll(RegExp(r'\.$'), '');
}

/// Cantidad para leerla, como en Bolivia: 24.667,05.
String formatoCantidad(double cantidad) {
  final partes = cantidadEditable(cantidad.abs()).split('.');
  final miles = partes[0].replaceAllMapped(RegExp(r'\B(?=(\d{3})+$)'), (_) => '.');
  final decimales = partes.length > 1 ? ',${partes[1]}' : '';
  return '${cantidad < 0 ? '-' : ''}$miles$decimales';
}

/// Total para un resumen, redondeado a dos decimales: 25.018,9562 → 25.018,96.
String formatoTotal(double cantidad) => formatoCantidad((cantidad * 100).roundToDouble() / 100);

/// "1 usuario", "3 usuarios"; el plural se indica cuando no basta con agregar "s".
String contar(int cantidad, String singular, [String? plural]) =>
    '$cantidad ${cantidad == 1 ? singular : plural ?? '${singular}s'}';

/// Texto de un código de la API para mostrar: EN_PRODUCCION → En producción.
String etiqueta(String codigo) {
  const conocidas = {
    'EN_PRODUCCION': 'En producción',
    'AJUSTE_POSITIVO': 'Ajuste +',
    'AJUSTE_NEGATIVO': 'Ajuste −',
    'MATERIA_PRIMA': 'Materia prima',
    'PRODUCTO_TERMINADO': 'Producto terminado',
    'PENDIENTE_VERIFICACION': 'Por verificar',
    'BASICO': 'Básico',
    'JEFE_PRODUCCION': 'Jefe de producción',
    'SIMULACION': 'Simulación',
    'PRODUCCION': 'Producción',
    'CRITICA': 'Crítica',
    'EXCEPCION_MRP': 'Excepción MRP',
    'ANOMALIA': 'Anomalía',
    'RECEPCION_COMPRA': 'Recepción de compra',
    'INVENTARIO_FISICO': 'Inventario físico',
  };
  final conocida = conocidas[codigo];
  if (conocida != null) return conocida;
  final texto = codigo.replaceAll('_', ' ').toLowerCase();
  return texto.isEmpty ? texto : texto[0].toUpperCase() + texto.substring(1);
}

void avisar(BuildContext context, String mensaje, {bool error = false}) {
  final esquema = Theme.of(context).colorScheme;
  ScaffoldMessenger.of(context)
    ..hideCurrentSnackBar()
    ..showSnackBar(SnackBar(
      content: Text(mensaje),
      backgroundColor: error ? esquema.error : null,
    ));
}

/// Muestra el error de una llamada; si el servidor rechazó el token, cierra la sesión y la app
/// vuelve al inicio de sesión.
void mostrarError(BuildContext context, ApiError error) {
  if (error.sinSesion) {
    SesionAlcance.leer(context).cerrar();
    return;
  }
  avisar(context, error.mensaje, error: true);
}

/// Etiqueta de color para estados y severidades.
/// Pide confirmación antes de una acción; devuelve true si el usuario acepta.
Future<bool> confirmar(BuildContext context, {required String titulo, required String mensaje,
    required String accion, bool destructiva = false}) async {
  final respuesta = await showDialog<bool>(
    context: context,
    builder: (context) => AlertDialog(
      title: Text(titulo),
      content: Text(mensaje),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Volver')),
        FilledButton(
          style: destructiva ? FilledButton.styleFrom(backgroundColor: Theme.of(context).colorScheme.error) : null,
          onPressed: () => Navigator.pop(context, true),
          child: Text(accion),
        ),
      ],
    ),
  );
  return respuesta ?? false;
}

/// Pide un texto obligatorio (por ejemplo, el motivo de un rechazo); null si se cancela.
Future<String?> pedirTexto(BuildContext context, {required String titulo, required String etiqueta,
    required String accion}) {
  return showDialog<String>(
    context: context,
    builder: (_) => _DialogoTexto(titulo: titulo, etiqueta: etiqueta, accion: accion),
  );
}

class _DialogoTexto extends StatefulWidget {
  const _DialogoTexto({required this.titulo, required this.etiqueta, required this.accion});

  final String titulo;
  final String etiqueta;
  final String accion;

  @override
  State<_DialogoTexto> createState() => _DialogoTextoState();
}

class _DialogoTextoState extends State<_DialogoTexto> {
  final _texto = TextEditingController();

  @override
  void dispose() {
    _texto.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return AlertDialog(
      title: Text(widget.titulo),
      content: TextField(
        controller: _texto,
        autofocus: true,
        maxLength: 500,
        maxLines: 3,
        minLines: 1,
        decoration: InputDecoration(labelText: widget.etiqueta),
        onChanged: (_) => setState(() {}),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: const Text('Volver')),
        FilledButton(
          onPressed: _texto.text.trim().isEmpty ? null : () => Navigator.pop(context, _texto.text.trim()),
          child: Text(widget.accion),
        ),
      ],
    );
  }
}

class Insignia extends StatelessWidget {
  const Insignia(this.texto, {super.key, this.color});

  final String texto;
  final Color? color;

  @override
  Widget build(BuildContext context) {
    final base = color ?? Theme.of(context).colorScheme.primary;
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
      decoration: BoxDecoration(
        color: base.withValues(alpha: 0.12),
        borderRadius: BorderRadius.circular(999),
      ),
      child: Text(
        texto,
        style: Theme.of(context).textTheme.labelSmall?.copyWith(color: base, fontWeight: FontWeight.w600),
      ),
    );
  }
}

/// Mensaje centrado para listas vacías y errores. Es desplazable para poder tirar y recargar.
class MensajeEstado extends StatelessWidget {
  const MensajeEstado({super.key, required this.icono, required this.titulo, this.detalle, this.accion});

  final IconData icono;
  final String titulo;
  final String? detalle;
  final Widget? accion;

  @override
  Widget build(BuildContext context) {
    final tema = Theme.of(context);
    return LayoutBuilder(
      builder: (context, limites) => ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        children: [
          ConstrainedBox(
            constraints: BoxConstraints(minHeight: limites.maxHeight),
            child: Padding(
              padding: const EdgeInsets.all(32),
              child: Column(
                mainAxisAlignment: MainAxisAlignment.center,
                children: [
                  Icon(icono, size: 48, color: tema.colorScheme.outline),
                  const SizedBox(height: 12),
                  Text(titulo, style: tema.textTheme.titleMedium, textAlign: TextAlign.center),
                  if (detalle != null) ...[
                    const SizedBox(height: 6),
                    Text(
                      detalle!,
                      textAlign: TextAlign.center,
                      style: tema.textTheme.bodyMedium?.copyWith(color: tema.colorScheme.onSurfaceVariant),
                    ),
                  ],
                  if (accion != null) ...[const SizedBox(height: 16), accion!],
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}

/// Carga datos de la API con estados de carga, error con reintento y "tirar para recargar".
/// Si el servidor rechaza el token, cierra la sesión y la app vuelve al inicio de sesión.
class VistaRemota<T> extends StatefulWidget {
  const VistaRemota({super.key, required this.cargar, required this.construir});

  final Future<T> Function(ApiCliente api) cargar;
  final Widget Function(BuildContext context, T datos) construir;

  @override
  State<VistaRemota<T>> createState() => VistaRemotaState<T>();
}

class VistaRemotaState<T> extends State<VistaRemota<T>> {
  late Future<T> _futuro;

  @override
  void initState() {
    super.initState();
    _futuro = _pedir();
  }

  Future<T> _pedir() async {
    final sesion = SesionAlcance.leer(context);
    try {
      return await widget.cargar(sesion.api);
    } on ApiError catch (e) {
      if (e.sinSesion) await sesion.cerrar();
      rethrow;
    }
  }

  Future<void> recargar() async {
    final futuro = _pedir();
    // Con llaves: una flecha devolvería el Future y, en depuración, setState lo rechaza sin redibujar.
    setState(() {
      _futuro = futuro;
    });
    try {
      await futuro;
    } catch (_) {
      // El error ya se muestra en pantalla.
    }
  }

  @override
  Widget build(BuildContext context) {
    return FutureBuilder<T>(
      future: _futuro,
      builder: (context, foto) {
        // Al recargar se siguen mostrando los datos anteriores hasta que lleguen los nuevos.
        if (foto.hasData) {
          return RefreshIndicator(onRefresh: recargar, child: widget.construir(context, foto.data as T));
        }
        if (foto.connectionState != ConnectionState.done) {
          return const Center(child: CircularProgressIndicator());
        }
        return MensajeEstado(
          icono: Icons.cloud_off_outlined,
          titulo: 'No se pudo cargar',
          detalle: foto.error?.toString(),
          accion: FilledButton.tonal(onPressed: recargar, child: const Text('Reintentar')),
        );
      },
    );
  }
}
