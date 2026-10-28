import 'package:flutter/material.dart';

import '../servicios/api.dart';
import '../servicios/sesion.dart';

class LoginPantalla extends StatefulWidget {
  const LoginPantalla({super.key});

  @override
  State<LoginPantalla> createState() => _LoginPantallaState();
}

class _LoginPantallaState extends State<LoginPantalla> {
  final _formulario = GlobalKey<FormState>();
  final _email = TextEditingController();
  final _clave = TextEditingController();
  late final TextEditingController _servidor;
  bool _verClave = false;
  bool _enviando = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    _servidor = TextEditingController(text: SesionAlcance.leer(context).servidor);
  }

  @override
  void dispose() {
    _email.dispose();
    _clave.dispose();
    _servidor.dispose();
    super.dispose();
  }

  Future<void> _ingresar() async {
    if (!_formulario.currentState!.validate()) return;
    final sesion = SesionAlcance.leer(context);
    setState(() {
      _enviando = true;
      _error = null;
    });
    try {
      await sesion.iniciar(_servidor.text, _email.text, _clave.text);
    } on ApiError catch (e) {
      if (mounted) setState(() => _error = e.sinSesion ? 'Correo o contraseña incorrectos.' : e.mensaje);
    } catch (_) {
      if (mounted) setState(() => _error = 'El servidor respondió algo inesperado. Revisa la dirección.');
    } finally {
      if (mounted) setState(() => _enviando = false);
    }
  }

  Future<void> _elegirServidor() async {
    final elegido = await showModalBottomSheet<String>(
      context: context,
      showDragHandle: true,
      builder: (context) => SafeArea(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            ListTile(
              leading: const Icon(Icons.cloud_outlined),
              title: const Text('Nube'),
              subtitle: const Text(servidorNube),
              onTap: () => Navigator.of(context).pop(servidorNube),
            ),
            ListTile(
              leading: const Icon(Icons.computer_outlined),
              title: const Text('Equipo local'),
              subtitle: const Text(servidorLocal),
              onTap: () => Navigator.of(context).pop(servidorLocal),
            ),
          ],
        ),
      ),
    );
    if (elegido != null) setState(() => _servidor.text = elegido);
  }

  @override
  Widget build(BuildContext context) {
    final tema = Theme.of(context);
    return Scaffold(
      body: SafeArea(
        child: Center(
          child: SingleChildScrollView(
            padding: const EdgeInsets.all(24),
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 420),
              child: Form(
                key: _formulario,
                child: AutofillGroup(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      Icon(Icons.precision_manufacturing_outlined, size: 56, color: tema.colorScheme.primary),
                      const SizedBox(height: 12),
                      Text('NexoMRP', textAlign: TextAlign.center, style: tema.textTheme.headlineMedium),
                      Text(
                        'Inventario y planificación desde tu teléfono',
                        textAlign: TextAlign.center,
                        style: TextStyle(color: tema.colorScheme.onSurfaceVariant),
                      ),
                      const SizedBox(height: 32),
                      TextFormField(
                        controller: _email,
                        keyboardType: TextInputType.emailAddress,
                        autofillHints: const [AutofillHints.email],
                        textInputAction: TextInputAction.next,
                        decoration: const InputDecoration(labelText: 'Correo', prefixIcon: Icon(Icons.mail_outline)),
                        validator: (texto) =>
                            (texto ?? '').contains('@') ? null : 'Escribe un correo válido',
                      ),
                      const SizedBox(height: 12),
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
                            tooltip: _verClave ? 'Ocultar' : 'Mostrar',
                            icon: Icon(_verClave ? Icons.visibility_off_outlined : Icons.visibility_outlined),
                            onPressed: () => setState(() => _verClave = !_verClave),
                          ),
                        ),
                        validator: (texto) => (texto ?? '').isEmpty ? 'Escribe tu contraseña' : null,
                      ),
                      const SizedBox(height: 12),
                      TextFormField(
                        controller: _servidor,
                        keyboardType: TextInputType.url,
                        decoration: InputDecoration(
                          labelText: 'Servidor',
                          prefixIcon: const Icon(Icons.dns_outlined),
                          suffixIcon: IconButton(
                            tooltip: 'Elegir servidor',
                            icon: const Icon(Icons.expand_more),
                            onPressed: _elegirServidor,
                          ),
                        ),
                        validator: (texto) {
                          final uri = Uri.tryParse((texto ?? '').trim());
                          return uri != null && (uri.scheme == 'http' || uri.scheme == 'https') && uri.host.isNotEmpty
                              ? null
                              : 'Escribe una dirección http(s) válida';
                        },
                      ),
                      if (_error != null) ...[
                        const SizedBox(height: 16),
                        Text(_error!, style: TextStyle(color: tema.colorScheme.error)),
                      ],
                      const SizedBox(height: 24),
                      FilledButton(
                        onPressed: _enviando ? null : _ingresar,
                        style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(48)),
                        child: _enviando
                            ? const SizedBox.square(dimension: 20, child: CircularProgressIndicator(strokeWidth: 2))
                            : const Text('Iniciar sesión'),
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
