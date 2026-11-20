import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';

import 'pantallas/empresas.dart';
import 'pantallas/inicio.dart';
import 'pantallas/login.dart';
import 'pantallas/notificaciones.dart';
import 'pantallas/plataforma.dart';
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
  final _mensajes = GlobalKey<ScaffoldMessengerState>();

  @override
  void initState() {
    super.initState();
    widget.sesion.addListener(_alCambiarSesion);
    Avisos.instancia.alAbrir = _abrirAviso;
    Avisos.instancia.alLlegarConLaAppAbierta = _mostrarAviso;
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
    Avisos.instancia.alLlegarConLaAppAbierta = null;
    super.dispose();
  }

  /// Al cerrar la sesión (o si el servidor la rechaza) se cierran las pantallas abiertas.
  void _alCambiarSesion() {
    if (!widget.sesion.iniciada) _navegador.currentState?.popUntil((ruta) => ruta.isFirst);
  }

  /// Un aviso que llega con la app abierta se muestra abajo, con "Ver" para abrir las notificaciones.
  void _mostrarAviso(String titulo, String cuerpo, String ruta) {
    if (!widget.sesion.iniciada) return;
    _mensajes.currentState?.showSnackBar(
      SnackBar(
        behavior: SnackBarBehavior.floating,
        duration: const Duration(seconds: 8),
        // Con "Ver", Flutter la dejaría fija hasta tocarla y taparía la pantalla; el aviso sigue en Alertas.
        persist: false,
        content: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(titulo, style: const TextStyle(fontWeight: FontWeight.w700)),
            if (cuerpo.isNotEmpty) Text(cuerpo, maxLines: 3, overflow: TextOverflow.ellipsis),
          ],
        ),
        action: SnackBarAction(label: 'Ver', onPressed: () => _abrirAviso(ruta)),
      ),
    );
  }

  /// Tocar un aviso abre las notificaciones de la cuenta, donde está el detalle y el enlace a la pantalla. Al
  /// Super Admin, los pagos por verificar o las empresas.
  void _abrirAviso(String ruta) {
    Avisos.instancia.rutaPendiente = null;
    final navegador = _navegador.currentState;
    final sesion = widget.sesion;
    if (navegador == null || !sesion.iniciada) return;
    final Widget? pantalla = sesion.usuario!.esSuperAdmin
        ? (ruta.contains('pagos') ? const PagosPantalla() : const EmpresasPantalla())
        : sesion.puedeRecibirAvisos
            ? const NotificacionesPantalla()
            : null;
    if (pantalla == null) return;
    navegador.popUntil((r) => r.isFirst);
    navegador.push(MaterialPageRoute(builder: (_) => pantalla));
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
          scaffoldMessengerKey: _mensajes,
          debugShowCheckedModeBanner: false,
          // Español de Bolivia: fechas, "Cancelar/Aceptar" del selector y textos de accesibilidad.
          locale: const Locale('es', 'BO'),
          supportedLocales: const [Locale('es', 'BO'), Locale('es')],
          localizationsDelegates: GlobalMaterialLocalizations.delegates,
          theme: temaDe(sesion.apariencia, Brightness.light),
          darkTheme: temaDe(sesion.apariencia, Brightness.dark),
          themeMode: sesion.modoTema,
          home: sesion.iniciada ? const InicioPantalla() : const LoginPantalla(),
        ),
      ),
    );
  }
}
