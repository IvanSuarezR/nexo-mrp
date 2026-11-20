import 'dart:async';

import 'package:firebase_core/firebase_core.dart';
import 'package:firebase_messaging/firebase_messaging.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter_local_notifications/flutter_local_notifications.dart';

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

  static const canal = AndroidNotificationChannel(
    'nexomrp_alertas',
    'Alertas de NexoMRP',
    description: 'Quiebres de stock, excepciones del MRP y compras por aprobar',
    importance: Importance.high,
  );

  final _locales = FlutterLocalNotificationsPlugin();
  bool _iniciado = false;
  bool _firebaseListo = false;
  String? _token;
  StreamSubscription<String>? _renovacion;

  /// Qué hacer al tocar un aviso (la app abre la pantalla de notificaciones).
  void Function(String ruta)? alAbrir;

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
    try {
      await _locales.initialize(
        settings: const InitializationSettings(android: AndroidInitializationSettings('@mipmap/ic_launcher')),
        onDidReceiveNotificationResponse: (respuesta) => _abrir(respuesta.payload),
      );
      await _locales
          .resolvePlatformSpecificImplementation<AndroidFlutterLocalNotificationsPlugin>()
          ?.createNotificationChannel(canal);
    } catch (e) {
      debugPrint('Sin notificaciones locales: $e');
    }
    // Con la app abierta Android no muestra el aviso: se muestra aquí, igual que con la app cerrada.
    FirebaseMessaging.onMessage.listen(_mostrar);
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
    await _locales.show(
      id: mensaje.messageId?.hashCode ?? DateTime.now().millisecondsSinceEpoch ~/ 1000,
      title: aviso.title,
      body: aviso.body,
      notificationDetails: NotificationDetails(
        android: AndroidNotificationDetails(
          canal.id,
          canal.name,
          channelDescription: canal.description,
          importance: Importance.high,
          priority: Priority.high,
          styleInformation: BigTextStyleInformation(aviso.body ?? ''),
        ),
      ),
      payload: (mensaje.data['ruta'] as String?) ?? '/notificaciones',
    );
  }

  /// Pide permiso, obtiene el token del teléfono y lo registra en la cuenta.
  Future<EstadoAvisos> activar(ApiCliente api) async {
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
        await api.post('/api/notificaciones/dispositivos', {'token': nuevo, 'plataforma': 'ANDROID'});
      } catch (_) {}
    });
    final respuesta = await api.post('/api/notificaciones/dispositivos', {'token': _token, 'plataforma': 'ANDROID'})
        as Map<String, dynamic>;
    final servidorActivo = respuesta['servicioActivo'] == true;
    return EstadoAvisos(
      telefonoListo: true,
      permitidos: true,
      servidorActivo: servidorActivo,
      mensaje: servidorActivo ? null : 'Tu teléfono quedó registrado, pero el servidor todavía no envía avisos push. '
          'Las alertas siguen en Notificaciones.',
    );
  }

  /// Deja de recibir avisos de esta cuenta en este teléfono (al apagarlos o al cerrar sesión).
  Future<void> desactivar(ApiCliente api) async {
    await _renovacion?.cancel();
    _renovacion = null;
    if (!_firebaseListo) return;
    final token = _token ?? await _tokenActual();
    if (token != null) {
      try {
        await api.post('/api/notificaciones/dispositivos/quitar', {'token': token});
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
