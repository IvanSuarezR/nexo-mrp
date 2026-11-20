import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';

import '../servicios/api.dart';
import '../servicios/avisos.dart';
import '../servicios/sesion.dart';
import '../tema.dart';
import '../widgets/comunes.dart';

/// Ajustes de la persona: su apariencia (la misma elección que en la web), su cuenta y la salida.
class AjustesPantalla extends StatelessWidget {
  const AjustesPantalla({super.key});

  Future<void> _cerrarSesion(BuildContext context) async {
    final sesion = SesionAlcance.leer(context);
    final confirmado = await confirmar(
      context,
      titulo: 'Cerrar sesión',
      mensaje: '¿Quieres salir de tu cuenta en este teléfono?',
      accion: 'Salir',
    );
    if (confirmado) await sesion.cerrar();
  }

  @override
  Widget build(BuildContext context) {
    final sesion = SesionAlcance.de(context);
    final usuario = sesion.usuario!;
    final tema = Theme.of(context);
    final esquema = tema.colorScheme;

    return Scaffold(
      appBar: AppBar(title: const Text('Ajustes')),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
        children: [
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Row(
                children: [
                  CircleAvatar(
                    radius: 26,
                    backgroundColor: esquema.primary,
                    foregroundColor: esquema.onPrimary,
                    child: Text(usuario.iniciales, style: const TextStyle(fontWeight: FontWeight.w800)),
                  ),
                  const SizedBox(width: 14),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(usuario.nombre, style: tema.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w700)),
                        Text(usuario.email, style: TextStyle(color: esquema.onSurfaceVariant)),
                        const SizedBox(height: 6),
                        Wrap(
                          spacing: 6,
                          runSpacing: 6,
                          children: [
                            Insignia(usuario.nivelEtiqueta),
                            if (!usuario.esSuperAdmin)
                              for (final rol in usuario.roles.where((r) => r != 'ADMINISTRADOR').take(3))
                                Insignia(etiqueta(rol), color: esquema.tertiary),
                          ],
                        ),
                      ],
                    ),
                  ),
                ],
              ),
            ),
          ),
          const SizedBox(height: 20),
          Text('Apariencia', style: tema.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
          const SizedBox(height: 4),
          Text(
            'Solo cambia tu pantalla. Se guarda en tu cuenta, también para la web.',
            style: TextStyle(color: esquema.onSurfaceVariant, fontSize: 13),
          ),
          const SizedBox(height: 10),
          Card(
            clipBehavior: Clip.antiAlias,
            child: RadioGroup<TemaPropio>(
              groupValue: sesion.temaPropio,
              onChanged: (elegido) {
                if (elegido != null) sesion.cambiarTema(elegido);
              },
              child: Column(
                children: [
                  for (final opcion in TemaPropio.values)
                    RadioListTile<TemaPropio>(
                      value: opcion,
                      secondary: Icon(switch (opcion) {
                        TemaPropio.empresa => Icons.apartment_outlined,
                        TemaPropio.claro => Icons.light_mode_outlined,
                        TemaPropio.oscuro => Icons.dark_mode_outlined,
                        TemaPropio.sistema => Icons.brightness_auto_outlined,
                      }),
                      // El Super Admin no pertenece a una empresa: su opción base es la de la plataforma.
                      title: Text(
                        opcion == TemaPropio.empresa && usuario.esSuperAdmin ? 'Predeterminado' : opcion.etiqueta,
                      ),
                      subtitle: switch (opcion) {
                        TemaPropio.empresa when usuario.esSuperAdmin => const Text('El modo claro de la plataforma'),
                        TemaPropio.empresa => Text(
                          'El modo que eligió tu empresa (hoy, ${sesion.apariencia.oscuro ? 'oscuro' : 'claro'})',
                        ),
                        TemaPropio.sistema => const Text('Sigue el modo claro u oscuro del teléfono'),
                        _ => null,
                      },
                    ),
                ],
              ),
            ),
          ),
          // En los Ajustes de todas las cuentas: qué avisos llegan lo decide el rol de cada una.
          const SizedBox(height: 20),
          const _AvisosTelefono(),
          const SizedBox(height: 20),
          Text('Cuenta', style: tema.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
          const SizedBox(height: 10),
          Card(
            clipBehavior: Clip.antiAlias,
            child: Column(
              children: [
                ListTile(
                  leading: const Icon(Icons.password_outlined),
                  title: const Text('Cambiar mi contraseña'),
                  subtitle: const Text('En la web: tu nombre › Mi Perfil › Editar perfil'),
                  onTap: () => avisar(context, 'Cámbiala en la web desde Mi Perfil; la app usará la nueva.'),
                ),
                const Divider(height: 1),
                ListTile(
                  leading: Icon(Icons.logout, color: esquema.error),
                  title: Text(
                    'Cerrar sesión',
                    style: TextStyle(color: esquema.error, fontWeight: FontWeight.w600),
                  ),
                  onTap: () => _cerrarSesion(context),
                ),
              ],
            ),
          ),
          const SizedBox(height: 24),
          Center(
            child: Text(
              // En las compilaciones de prueba se indica a qué servidor se conecta.
              kReleaseMode ? 'NexoMRP móvil' : 'NexoMRP móvil · ${sesion.servidor}',
              style: tema.textTheme.bodySmall?.copyWith(color: esquema.onSurfaceVariant),
            ),
          ),
        ],
      ),
    );
  }
}


/// HU-46: avisos push en este teléfono. Encender pide el permiso de Android y registra el teléfono en la cuenta.
class _AvisosTelefono extends StatefulWidget {
  const _AvisosTelefono();

  @override
  State<_AvisosTelefono> createState() => _AvisosTelefonoState();
}

class _AvisosTelefonoState extends State<_AvisosTelefono> {
  bool _ocupado = false;

  Future<void> _cambiar(bool encendidos) async {
    final sesion = SesionAlcance.leer(context);
    setState(() => _ocupado = true);
    final estado = await sesion.cambiarAvisos(encendidos);
    if (!mounted) return;
    setState(() => _ocupado = false);
    if (encendidos && estado?.mensaje != null) avisar(context, estado!.mensaje!);
  }

  Future<void> _probar() async {
    final sesion = SesionAlcance.leer(context);
    setState(() => _ocupado = true);
    try {
      final r = await sesion.api.post('${sesion.rutaAvisos}/prueba', {}) as Map<String, dynamic>;
      if (!mounted) return;
      final enviados = (r['enviados'] as num?)?.toInt() ?? 0;
      avisar(
        context,
        r['servicioActivo'] != true
            ? 'El servidor todavía no envía avisos push.'
            : enviados > 0
                ? 'Aviso enviado. Llega en unos segundos.'
                : 'Este teléfono no está registrado. Apaga y enciende los avisos.',
      );
    } on ApiError catch (e) {
      if (mounted) avisar(context, e.mensaje);
    } finally {
      if (mounted) setState(() => _ocupado = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final sesion = SesionAlcance.de(context);
    final tema = Theme.of(context);
    final esquema = tema.colorScheme;
    final EstadoAvisos? estado = sesion.estadoAvisos;
    final encendidos = sesion.avisosEncendidos;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text('Avisos en este teléfono', style: tema.textTheme.titleSmall?.copyWith(fontWeight: FontWeight.w700)),
        const SizedBox(height: 4),
        Text(
          sesion.usuario?.esSuperAdmin == true
              ? 'Pagos por verificar y empresas nuevas, aunque la app esté cerrada.'
              : 'Quiebres de stock, el resumen de cada corrida MRP y las compras por aprobar, según tu rol, aunque la '
                  'app esté cerrada.',
          style: TextStyle(color: esquema.onSurfaceVariant, fontSize: 13),
        ),
        const SizedBox(height: 10),
        if (!sesion.planConAvisos)
          const Card(
            child: ListTile(
              leading: Icon(Icons.notifications_off_outlined),
              title: Text('El plan de tu empresa no incluye avisos'),
              subtitle: Text('El administrador puede cambiar de plan en Mi suscripción, desde la web.'),
            ),
          )
        else
          Card(
          clipBehavior: Clip.antiAlias,
          child: Column(
            children: [
              SwitchListTile(
                secondary: const Icon(Icons.notifications_active_outlined),
                title: const Text('Recibir avisos'),
                subtitle: Text(
                  !encendidos
                      ? 'Apagados en este teléfono'
                      : estado == null
                          ? 'Registrando el teléfono…'
                          : estado.activos
                              ? 'Activos'
                              : (estado.mensaje ?? 'Sin avisos por ahora'),
                ),
                value: encendidos,
                onChanged: _ocupado ? null : _cambiar,
              ),
              if (encendidos) ...[
                const Divider(height: 1),
                ListTile(
                  leading: const Icon(Icons.send_outlined),
                  title: const Text('Enviar un aviso de prueba'),
                  subtitle: const Text('Comprueba que este teléfono recibe las alertas'),
                  enabled: !_ocupado,
                  onTap: _probar,
                ),
              ],
            ],
          ),
        ),
        if (sesion.planConAvisos && !sesion.puedeRecibirAvisos && sesion.usuario?.esSuperAdmin != true)
          Padding(
            padding: const EdgeInsets.fromLTRB(4, 8, 4, 0),
            child: Text(
              'Con tu rol todavía no te llegan avisos de la empresa. El administrador puede darte el permiso de ver '
              'alertas.',
              style: TextStyle(color: esquema.onSurfaceVariant, fontSize: 13),
            ),
          ),
      ],
    );
  }
}
