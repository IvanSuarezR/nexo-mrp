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

/// Cantidad sin ceros de más: 12, 12.5, 0.125.
String formatoCantidad(double cantidad) {
  if (cantidad == cantidad.roundToDouble()) return cantidad.toStringAsFixed(0);
  return cantidad.toStringAsFixed(4).replaceAll(RegExp(r'0+$'), '').replaceAll(RegExp(r'\.$'), '');
}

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
    setState(() => _futuro = futuro);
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
