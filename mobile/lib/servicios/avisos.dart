import 'dart:async';

import 'package:firebase_core/firebase_core.dart';
import 'package:firebase_messaging/firebase_messaging.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

import 'api.dart';

// El backend envía con la API HTTP v1 de FCM al token de registro clásico (getToken). firebase_messaging 17 marca
// esas funciones como obsoletas en favor del envío directo por Firebase Installation ID, que es más nuevo; se
// mantienen a propósito mientras el envío por token siga siendo el que documenta la API v1.
// ignore_for_file: deprecated_member_use

/// Aviso en segundo plano: Android ya muestra la notificación que trae el mensaje; aquí no hay nada que hacer,
/// pero Firebase exige un manejador de nivel superior para despertar la app.
@pragma('vm:entry-point')
Future<void> _alRecibirEnSegundoPlano(RemoteMessage mensaje) async {}

/// Estado de los avisos push de esta cuenta en este teléfono.
class EstadoAvisos {
  const EstadoAvisos({required this.telefonoListo, required this.permitidos, this.servidorActivo, this.mensaje});

  /// Firebase está configurado en esta compilación y el teléfono tiene Google Play Services.
  final bool telefonoListo;

  /// La persona permitió las notificaciones en Android.
  final bool permitidos;

  /// El servidor tiene Firebase configurado (null si no se pudo preguntar).
  final bool? servidorActivo;

  /// Lo que hay que decirle a la persona, si algo falta.
  final String? mensaje;

  bool get activos => telefonoListo && permitidos && servidorActivo == true;
}

/// Avisos push con Firebase Cloud Messaging (HU-46): quiebres de stock, el resumen de cada corrida MRP y las
/// compras por aprobar llegan al teléfono aunque la app esté cerrada.
class Avisos {
  Avisos._();

  static final instancia = Avisos._();

  /// Canal de Android de los avisos; lo crea MainActivity.kt y AndroidManifest.xml lo nombra por defecto.
  static const canal = 'nexomrp_alertas';

  bool _iniciado = false;
  bool _firebaseListo = false;
  String? _token;
  StreamSubscription<String>? _renovacion;

  /// Qué hacer al tocar un aviso (la app abre la pantalla de notificaciones).
  void Function(String ruta)? alAbrir;

  /// Con la app abierta Android no muestra el aviso: la app lo muestra como un mensaje con "Ver".
  void Function(String titulo, String cuerpo, String ruta)? alLlegarConLaAppAbierta;

  /// Ruta del aviso que abrió la app desde cerrada, para abrirla cuando haya sesión.
  String? rutaPendiente;

  bool get firebaseListo => _firebaseListo;

  /// Se llama una vez al arrancar. Sin configuración de Firebase (o en pruebas) la app sigue sin avisos push.
  Future<void> iniciar() async {
    if (_iniciado) return;
    _iniciado = true;
    try {
      await Firebase.initializeApp();
      _firebaseListo = true;
    } catch (e) {
      debugPrint('Avisos push no disponibles: $e');
      return;
    }
    FirebaseMessaging.onBackgroundMessage(_alRecibirEnSegundoPlano);
    // Con la app abierta Firebase no pone el aviso en la bandeja: lo pone la app (MainActivity), igual que cerrada.
    FirebaseMessaging.onMessage.listen(_mostrar);
    _canalAndroid.setMethodCallHandler((llamada) async {
      if (llamada.method == 'abrir') _abrir(llamada.arguments as String?);
    });
    try {
      final rutaLocal = await _canalAndroid.invokeMethod<String>('rutaInicial');
      if (rutaLocal != null) rutaPendiente = rutaLocal;
    } catch (_) {}
    FirebaseMessaging.onMessageOpenedApp.listen((m) => _abrir(m.data['ruta'] as String?));
    final inicial = await FirebaseMessaging.instance.getInitialMessage();
    if (inicial != null) rutaPendiente = (inicial.data['ruta'] as String?) ?? '/notificaciones';
  }

  void _abrir(String? ruta) {
    final destino = (ruta == null || ruta.isEmpty) ? '/notificaciones' : ruta;
    if (alAbrir != null) {
      alAbrir!(destino);
    } else {
      rutaPendiente = destino;
    }
  }

  Future<void> _mostrar(RemoteMessage mensaje) async {
    final aviso = mensaje.notification;
    if (aviso == null) return;
    final titulo = aviso.title ?? 'NexoMRP';
    final cuerpo = aviso.body ?? '';
    final ruta = (mensaje.data['ruta'] as String?) ?? '/notificaciones';
    try {
      // Notificación de Android con la app abierta: suena, aparece arriba y queda en la bandeja.
      await _canalAndroid.invokeMethod('mostrar', {'titulo': titulo, 'cuerpo': cuerpo, 'ruta': ruta});
    } catch (_) {
      alLlegarConLaAppAbierta?.call(titulo, cuerpo, ruta);
    }
  }

  /// Dónde se registra el teléfono: las cuentas de una empresa y el Super Admin (avisos de la plataforma).
  static const rutaEmpresa = '/api/notificaciones/dispositivos';
  static const rutaPlataforma = '/api/saas/superadmin/dispositivos';

  static const _canalAndroid = MethodChannel('nexomrp/avisos');

  /// Pide permiso, obtiene el token del teléfono y lo registra en la cuenta.
  Future<EstadoAvisos> activar(ApiCliente api, {String ruta = rutaEmpresa}) async {
    if (!_firebaseListo) {
      return const EstadoAvisos(
        telefonoListo: false,
        permitidos: false,
        mensaje: 'Este teléfono no puede recibir avisos: le falta Google Play Services o esta versión de la app '
            'no tiene Firebase.',
      );
    }
    final permiso = await FirebaseMessaging.instance.requestPermission();
    final permitidos = permiso.authorizationStatus == AuthorizationStatus.authorized ||
        permiso.authorizationStatus == AuthorizationStatus.provisional;
    if (!permitidos) {
      return const EstadoAvisos(
        telefonoListo: true,
        permitidos: false,
        mensaje: 'Las notificaciones de NexoMRP están bloqueadas. Permítelas en Ajustes del teléfono › Apps › '
            'NexoMRP › Notificaciones.',
      );
    }
    try {
      _token = await FirebaseMessaging.instance.getToken();
    } catch (e) {
      return EstadoAvisos(telefonoListo: true, permitidos: true, mensaje: 'No se pudo obtener el registro del '
          'teléfono en Firebase. Revisa la conexión e inténtalo de nuevo.');
    }
    if (_token == null) {
      return const EstadoAvisos(telefonoListo: true, permitidos: true, mensaje: 'Firebase no entregó el registro '
          'del teléfono. Inténtalo de nuevo en unos segundos.');
    }
    await _renovacion?.cancel();
    _renovacion = FirebaseMessaging.instance.onTokenRefresh.listen((nuevo) async {
      _token = nuevo;
      try {
        await api.post(ruta, {'token': nuevo, 'plataforma': 'ANDROID'});
      } catch (_) {}
    });
    final respuesta = await api.post(ruta, {'token': _token, 'plataforma': 'ANDROID'}) as Map<String, dynamic>;
    final servidorActivo = respuesta['servicioActivo'] == true;
    return EstadoAvisos(
      telefonoListo: true,
      permitidos: true,
      servidorActivo: servidorActivo,
      mensaje: servidorActivo ? null : 'Tu teléfono quedó registrado, pero el servidor todavía no envía avisos push. '
          'Las alertas siguen en Notificaciones.',
    );
  }

  /// Quita de la bandeja los avisos de la cuenta que salió, para que no los vea quien entre después.
  Future<void> limpiarBandeja() async {
    try {
      await _canalAndroid.invokeMethod('limpiar');
    } catch (_) {}
  }

  /// Deja de recibir avisos de esta cuenta en este teléfono (al apagarlos o al cerrar sesión).
  Future<void> desactivar(ApiCliente api, {String ruta = rutaEmpresa}) async {
    await _renovacion?.cancel();
    _renovacion = null;
    if (!_firebaseListo) return;
    final token = _token ?? await _tokenActual();
    if (token != null) {
      try {
        await api.post('$ruta/quitar', {'token': token});
      } catch (_) {}
    }
    try {
      await FirebaseMessaging.instance.deleteToken();
    } catch (_) {}
    _token = null;
  }

  Future<String?> _tokenActual() async {
    try {
      return await FirebaseMessaging.instance.getToken();
    } catch (_) {
      return null;
    }
  }
}
