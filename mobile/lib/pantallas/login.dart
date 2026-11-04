import 'dart:async';
import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../servicios/api.dart';
import '../servicios/sesion.dart';
import '../tema.dart';

/// Inicio de sesión: la cabecera azul noche de la portada de la web y el formulario. El servidor
/// no se elige aquí: lo fija la compilación (ver `servidorApi`).
class LoginPantalla extends StatefulWidget {
  const LoginPantalla({super.key});

  @override
  State<LoginPantalla> createState() => _LoginPantallaState();
}

class _LoginPantallaState extends State<LoginPantalla> {
  final _formulario = GlobalKey<FormState>();
  final _email = TextEditingController();
  final _clave = TextEditingController();
  bool _verClave = false;
  bool _enviando = false;
  bool _demora = false;
  Timer? _aviso;
  String? _error;

  @override
  void dispose() {
    _aviso?.cancel();
    _email.dispose();
    _clave.dispose();
    super.dispose();
  }

  Future<void> _ingresar() async {
    // El teclado también envía el formulario: que no salga dos veces mientras espera.
    if (_enviando || !_formulario.currentState!.validate()) return;
    final sesion = SesionAlcance.leer(context);
    setState(() {
      _enviando = true;
      _error = null;
    });
    // Sin uso, la nube apaga el servidor: que no parezca que la app se quedó colgada mientras despierta.
    _aviso = Timer(const Duration(seconds: 4), () => setState(() => _demora = true));
    try {
      await sesion.iniciar(_email.text, _clave.text);
    } on ApiError catch (e) {
      if (mounted) setState(() => _error = e.sinSesion ? 'Correo o contraseña incorrectos.' : e.mensaje);
    } catch (_) {
      if (mounted) setState(() => _error = 'No pudimos iniciar sesión. Inténtalo de nuevo en unos segundos.');
    } finally {
      _aviso?.cancel();
      if (mounted) {
        setState(() {
          _enviando = false;
          _demora = false;
        });
      }
    }
  }

  void _olvideClave() {
    showModalBottomSheet<void>(
      context: context,
      showDragHandle: true,
      isScrollControlled: true,
      builder: (context) {
        final tema = Theme.of(context);
        return SafeArea(
          child: SingleChildScrollView(
            padding: const EdgeInsets.fromLTRB(24, 0, 24, 24),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text('¿Olvidaste tu contraseña?', style: tema.textTheme.titleLarge),
                const SizedBox(height: 12),
                const _Paso(
                  numero: 1,
                  texto: 'Pide al Admin de tu empresa un enlace de recuperación (lo genera en Usuarios).',
                ),
                const _Paso(numero: 2, texto: 'O abre NexoMRP en la web y toca "¿Olvidaste tu contraseña?".'),
                const _Paso(numero: 3, texto: 'Con el enlace defines una contraseña nueva y entras aquí con ella.'),
                const SizedBox(height: 8),
                FilledButton.tonal(
                  onPressed: () => Navigator.of(context).pop(),
                  style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(48)),
                  child: const Text('Entendido'),
                ),
              ],
            ),
          ),
        );
      },
    );
  }

  @override
  Widget build(BuildContext context) {
    final tema = Theme.of(context);
    final esquema = tema.colorScheme;
    // Formulario de hasta 440 px de ancho, centrado.
    final lateral = math.max(24.0, (MediaQuery.sizeOf(context).width - 440) / 2);
    return AnnotatedRegion<SystemUiOverlayStyle>(
      value: estiloBarraSobre(colorNoche),
      child: Scaffold(
        backgroundColor: colorNoche,
        body: SafeArea(
          bottom: false,
          child: LayoutBuilder(
            builder: (context, limites) => SingleChildScrollView(
              child: ConstrainedBox(
                constraints: BoxConstraints(minHeight: limites.maxHeight),
                // La hoja del formulario llega hasta el borde inferior aunque el contenido sea corto.
                child: IntrinsicHeight(
                  child: Column(
                    children: [
                      // Cabecera de marca
                      Padding(
                        padding: const EdgeInsets.fromLTRB(24, 32, 24, 28),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Row(
                              children: [
                                Container(
                                  width: 52,
                                  height: 52,
                                  padding: const EdgeInsets.all(6),
                                  decoration: BoxDecoration(
                                    color: Colors.white,
                                    borderRadius: BorderRadius.circular(14),
                                  ),
                                  child: Image.asset('assets/logo-nexo.png', fit: BoxFit.contain),
                                ),
                                const SizedBox(width: 12),
                                const Text(
                                  'NexoMRP',
                                  style: TextStyle(color: Colors.white, fontSize: 24, fontWeight: FontWeight.w800),
                                ),
                              ],
                            ),
                            const SizedBox(height: 28),
                            const Text(
                              'Planifica, controla y haz crecer tu producción.',
                              style: TextStyle(
                                color: Colors.white,
                                fontSize: 26,
                                height: 1.15,
                                fontWeight: FontWeight.w800,
                              ),
                            ),
                            const SizedBox(height: 10),
                            const Text(
                              'Escanea, registra movimientos y revisa tu planta desde el celular.',
                              style: TextStyle(color: Color(0xFFCBD5E1), fontSize: 14, height: 1.4),
                            ),
                          ],
                        ),
                      ),
                      // Formulario
                      Expanded(
                        child: Container(
                          width: double.infinity,
                          decoration: BoxDecoration(
                            color: esquema.surface,
                            borderRadius: const BorderRadius.vertical(top: Radius.circular(28)),
                          ),
                          // El ancho máximo va como margen y no como ConstrainedBox: así la altura del
                          // formulario se mide con su ancho real y la hoja no queda corta en una tablet.
                          padding: EdgeInsets.fromLTRB(lateral, 28, lateral, 24),
                          child: Form(
                            key: _formulario,
                            child: AutofillGroup(
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.stretch,
                                children: [
                                  Text(
                                    'Iniciar sesión',
                                    style: tema.textTheme.headlineSmall?.copyWith(fontWeight: FontWeight.w800),
                                  ),
                                  const SizedBox(height: 4),
                                  Text(
                                    'Usa el mismo correo y contraseña de la web.',
                                    style: TextStyle(color: esquema.onSurfaceVariant),
                                  ),
                                  const SizedBox(height: 24),
                                  TextFormField(
                                    controller: _email,
                                    keyboardType: TextInputType.emailAddress,
                                    autofillHints: const [AutofillHints.email],
                                    textInputAction: TextInputAction.next,
                                    decoration: const InputDecoration(
                                      labelText: 'Correo',
                                      prefixIcon: Icon(Icons.mail_outline),
                                    ),
                                    validator: (texto) =>
                                        (texto ?? '').contains('@') ? null : 'Escribe un correo válido',
                                  ),
                                  const SizedBox(height: 14),
                                  TextFormField(
                                    controller: _clave,
                                    obscureText: !_verClave,
                                    autofillHints: const [AutofillHints.password],
                                    textInputAction: TextInputAction.done,
                                    onFieldSubmitted: (_) => _ingresar(),
                                    decoration: InputDecoration(
                                      labelText: 'Contraseña',
                                      prefixIcon: const Icon(Icons.lock_outline),
                                      suffixIcon: IconButton(
                                        tooltip: _verClave ? 'Ocultar la contraseña' : 'Mostrar la contraseña',
                                        icon: Icon(
                                          _verClave ? Icons.visibility_off_outlined : Icons.visibility_outlined,
                                        ),
                                        onPressed: () => setState(() => _verClave = !_verClave),
                                      ),
                                    ),
                                    validator: (texto) => (texto ?? '').isEmpty ? 'Escribe tu contraseña' : null,
                                  ),
                                  Align(
                                    alignment: Alignment.centerRight,
                                    child: TextButton(
                                      onPressed: _olvideClave,
                                      child: const Text('¿Olvidaste tu contraseña?'),
                                    ),
                                  ),
                                  if (_error != null) ...[
                                    Container(
                                      padding: const EdgeInsets.all(12),
                                      decoration: BoxDecoration(
                                        color: esquema.errorContainer,
                                        borderRadius: BorderRadius.circular(12),
                                      ),
                                      child: Row(
                                        children: [
                                          Icon(Icons.error_outline, color: esquema.onErrorContainer, size: 20),
                                          const SizedBox(width: 8),
                                          Expanded(
                                            child: Text(_error!, style: TextStyle(color: esquema.onErrorContainer)),
                                          ),
                                        ],
                                      ),
                                    ),
                                    const SizedBox(height: 12),
                                  ],
                                  const SizedBox(height: 4),
                                  FilledButton(
                                    onPressed: _enviando ? null : _ingresar,
                                    style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(52)),
                                    child: _enviando
                                        ? const SizedBox.square(
                                            dimension: 20,
                                            child: CircularProgressIndicator(strokeWidth: 2),
                                          )
                                        : const Text('Iniciar sesión'),
                                  ),
                                  if (_demora) ...[
                                    const SizedBox(height: 10),
                                    Text(
                                      'El servidor está despertando. Puede tardar hasta 30 segundos.',
                                      textAlign: TextAlign.center,
                                      style: TextStyle(color: esquema.onSurfaceVariant),
                                    ),
                                  ],
                                  const SizedBox(height: 20),
                                  Text(
                                    '© ${DateTime.now().year} NexoMRP',
                                    textAlign: TextAlign.center,
                                    style: tema.textTheme.bodySmall?.copyWith(color: esquema.onSurfaceVariant),
                                  ),
                                ],
                              ),
                            ),
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

class _Paso extends StatelessWidget {
  const _Paso({required this.numero, required this.texto});

  final int numero;
  final String texto;

  @override
  Widget build(BuildContext context) {
    final esquema = Theme.of(context).colorScheme;
    return Padding(
      padding: const EdgeInsets.only(bottom: 12),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          CircleAvatar(
            radius: 12,
            backgroundColor: esquema.primaryContainer,
            foregroundColor: esquema.onPrimaryContainer,
            child: Text('$numero', style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w700)),
          ),
          const SizedBox(width: 10),
          Expanded(child: Text(texto)),
        ],
      ),
    );
  }
}
