import 'package:flutter/material.dart';

import 'pantallas/inicio.dart';
import 'pantallas/login.dart';
import 'pantallas/notificaciones.dart';
import 'servicios/avisos.dart';
import 'servicios/sesion.dart';
import 'tema.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  // HU-46: avisos push. Sin Firebase (o sin Google Play Services) la app funciona igual, sin avisos.
  await Avisos.instancia.iniciar();
  final sesion = Sesion();
  await sesion.cargar();
  runApp(NexoMrpApp(sesion: sesion));
}

class NexoMrpApp extends StatefulWidget {
  const NexoMrpApp({super.key, required this.sesion});

  final Sesion sesion;

  @override
  State<NexoMrpApp> createState() => _NexoMrpAppState();
}

class _NexoMrpAppState extends State<NexoMrpApp> {
  final _navegador = GlobalKey<NavigatorState>();

  @override
  void initState() {
    super.initState();
    widget.sesion.addListener(_alCambiarSesion);
    Avisos.instancia.alAbrir = _abrirAviso;
    // Un aviso que abrió la app desde cerrada se atiende cuando ya hay pantalla.
    WidgetsBinding.instance.addPostFrameCallback((_) {
      final pendiente = Avisos.instancia.rutaPendiente;
      if (pendiente != null) _abrirAviso(pendiente);
    });
  }

  @override
  void dispose() {
    widget.sesion.removeListener(_alCambiarSesion);
    Avisos.instancia.alAbrir = null;
    super.dispose();
  }

  /// Al cerrar la sesión (o si el servidor la rechaza) se cierran las pantallas abiertas.
  void _alCambiarSesion() {
    if (!widget.sesion.iniciada) _navegador.currentState?.popUntil((ruta) => ruta.isFirst);
  }

  /// Tocar un aviso abre las notificaciones de la cuenta, donde está el detalle y el enlace a la pantalla.
  void _abrirAviso(String ruta) {
    Avisos.instancia.rutaPendiente = null;
    final navegador = _navegador.currentState;
    if (navegador == null || !widget.sesion.iniciada || !widget.sesion.puedeRecibirAvisos) return;
    navegador.popUntil((r) => r.isFirst);
    navegador.push(MaterialPageRoute(builder: (_) => const NotificacionesPantalla()));
  }

  @override
  Widget build(BuildContext context) {
    final sesion = widget.sesion;
    return SesionAlcance(
      sesion: sesion,
      child: ListenableBuilder(
        listenable: sesion,
        builder: (context, _) => MaterialApp(
          title: 'NexoMRP',
          navigatorKey: _navegador,
          debugShowCheckedModeBanner: false,
          theme: temaDe(sesion.apariencia, Brightness.light),
          darkTheme: temaDe(sesion.apariencia, Brightness.dark),
          themeMode: sesion.modoTema,
          home: sesion.iniciada ? const InicioPantalla() : const LoginPantalla(),
        ),
      ),
    );
  }
}
