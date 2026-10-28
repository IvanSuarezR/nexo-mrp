import 'package:flutter/material.dart';

import 'pantallas/inicio.dart';
import 'pantallas/login.dart';
import 'servicios/sesion.dart';
import 'tema.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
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
  }

  @override
  void dispose() {
    widget.sesion.removeListener(_alCambiarSesion);
    super.dispose();
  }

  /// Al cerrar la sesión (o si el servidor la rechaza) se cierran las pantallas abiertas.
  void _alCambiarSesion() {
    if (!widget.sesion.iniciada) _navegador.currentState?.popUntil((ruta) => ruta.isFirst);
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
          themeMode: sesion.apariencia.modo,
          home: sesion.iniciada ? const InicioPantalla() : const LoginPantalla(),
        ),
      ),
    );
  }
}
