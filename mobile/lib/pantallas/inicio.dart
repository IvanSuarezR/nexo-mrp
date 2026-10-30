import 'package:flutter/material.dart';

import '../modulos.dart';
import '../servicios/sesion.dart';
import 'ayuda.dart';

class InicioPantalla extends StatelessWidget {
  const InicioPantalla({super.key});

  Future<void> _cerrarSesion(BuildContext context) async {
    final sesion = SesionAlcance.leer(context);
    final confirmado = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Cerrar sesión'),
        content: const Text('¿Quieres salir de tu cuenta en este teléfono?'),
        actions: [
          TextButton(onPressed: () => Navigator.of(context).pop(false), child: const Text('Cancelar')),
          FilledButton(onPressed: () => Navigator.of(context).pop(true), child: const Text('Salir')),
        ],
      ),
    );
    if (confirmado == true) await sesion.cerrar();
  }

  void _abrirAyuda(BuildContext context) =>
      Navigator.of(context).push(MaterialPageRoute<void>(builder: (_) => const AyudaPantalla()));

  @override
  Widget build(BuildContext context) {
    final sesion = SesionAlcance.de(context);
    final usuario = sesion.usuario!;
    final modulos = modulosMoviles.where((m) => m.visiblePara(usuario)).toList();
    final tema = Theme.of(context);

    return Scaffold(
      appBar: AppBar(
        title: const Text('NexoMRP'),
        actions: [
          IconButton(
            tooltip: 'Ayuda',
            icon: const Icon(Icons.help_outline),
            onPressed: () => _abrirAyuda(context),
          ),
          IconButton(
            tooltip: 'Cerrar sesión',
            icon: const Icon(Icons.logout),
            onPressed: () => _cerrarSesion(context),
          ),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Card(
            child: ListTile(
              leading: CircleAvatar(
                backgroundColor: tema.colorScheme.primaryContainer,
                foregroundColor: tema.colorScheme.onPrimaryContainer,
                child: Text(usuario.nombre.isEmpty ? '?' : usuario.nombre[0].toUpperCase()),
              ),
              title: Text(usuario.nombre),
              subtitle: Text(usuario.email),
              trailing: Chip(label: Text(usuario.nivelEtiqueta), visualDensity: VisualDensity.compact),
            ),
          ),
          const SizedBox(height: 20),
          if (modulos.isEmpty)
            Padding(
              padding: const EdgeInsets.all(24),
              child: Text(
                'Tu rol no tiene opciones disponibles en la app. Pide al administrador de tu empresa los '
                'permisos que necesitas.',
                textAlign: TextAlign.center,
                style: TextStyle(color: tema.colorScheme.onSurfaceVariant),
              ),
            )
          else
            // Dos columnas en el teléfono y más en pantallas anchas, con tarjetas de alto fijo.
            GridView(
              gridDelegate: const SliverGridDelegateWithMaxCrossAxisExtent(
                maxCrossAxisExtent: 220,
                mainAxisExtent: 148,
                mainAxisSpacing: 12,
                crossAxisSpacing: 12,
              ),
              shrinkWrap: true,
              physics: const NeverScrollableScrollPhysics(),
              children: [for (final modulo in modulos) _TarjetaModulo(modulo: modulo)],
            ),
          const SizedBox(height: 12),
          Card(
            clipBehavior: Clip.antiAlias,
            child: ListTile(
              leading: Icon(Icons.support_agent, color: tema.colorScheme.primary),
              title: const Text('Ayuda'),
              subtitle: const Text('Pregunta cómo hacer algo y recibe los pasos'),
              trailing: const Icon(Icons.chevron_right),
              onTap: () => _abrirAyuda(context),
            ),
          ),
        ],
      ),
    );
  }
}

class _TarjetaModulo extends StatelessWidget {
  const _TarjetaModulo({required this.modulo});

  final ModuloMovil modulo;

  @override
  Widget build(BuildContext context) {
    final tema = Theme.of(context);
    return Card(
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: () => Navigator.of(context).push(MaterialPageRoute<void>(builder: (_) => modulo.pantalla())),
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Icon(modulo.icono, size: 32, color: tema.colorScheme.primary),
              // Título a la misma altura en todas las tarjetas, aunque la descripción ocupe una línea.
              const SizedBox(height: 22),
              Text(modulo.titulo, style: tema.textTheme.titleMedium),
              const SizedBox(height: 2),
              Text(
                modulo.descripcion,
                maxLines: 2,
                overflow: TextOverflow.ellipsis,
                style: tema.textTheme.bodySmall?.copyWith(color: tema.colorScheme.onSurfaceVariant),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
