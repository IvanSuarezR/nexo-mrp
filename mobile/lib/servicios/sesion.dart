import 'dart:convert';

import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';

import '../tema.dart';
import 'api.dart';

/// Servidores conocidos. En el emulador, `adb reverse tcp:8080 tcp:8080` expone el backend local.
const servidorLocal = 'http://127.0.0.1:8080';
const servidorNube = 'https://nexomrp-backend-fetez4wexa-uc.a.run.app';

/// Las compilaciones de desarrollo apuntan al backend local; las de distribución, a la nube.
const servidorPorDefecto = kDebugMode ? servidorLocal : servidorNube;

/// Usuario autenticado con lo que decide qué ve en la app: roles, permisos y módulos del plan.
class Usuario {
  Usuario({
    required this.nombre,
    required this.email,
    required this.nivel,
    required this.roles,
    required this.permisos,
    required this.modulosPlan,
  });

  final String nombre;
  final String email;

  /// SUPER_ADMIN, ADMIN o USUARIO.
  final String nivel;
  final Set<String> roles;
  final Set<String> permisos;
  final Set<String> modulosPlan;

  bool get esSuperAdmin => nivel == 'SUPER_ADMIN' || roles.contains('SUPER_ADMIN');
  bool get esAdmin => roles.contains('ADMINISTRADOR');

  String get nivelEtiqueta => switch (nivel) {
        'SUPER_ADMIN' => 'Super Admin',
        'ADMIN' => 'Admin',
        _ => 'Usuario',
      };

  /// Mismo criterio que la web: el Admin de la empresa tiene todos los permisos de su plan.
  bool tienePermiso(String permiso) => esAdmin || permisos.contains(permiso);

  bool tieneModulo(String modulo) => modulosPlan.contains(modulo);

  factory Usuario.desdeLogin(Map<String, dynamic> usuario, String token) {
    final roles = ((usuario['roles'] as List?) ?? const []).map((r) => r.toString().toUpperCase()).toSet();
    return Usuario(
      nombre: (usuario['fullName'] ?? usuario['email'] ?? '').toString(),
      email: (usuario['email'] ?? '').toString(),
      nivel: (usuario['nivel'] ?? (roles.contains('SUPER_ADMIN') ? 'SUPER_ADMIN' : 'USUARIO')).toString(),
      roles: roles,
      permisos: permisosDelToken(token),
      modulosPlan: ((usuario['modulos'] as List?) ?? const []).map((m) => m.toString()).toSet(),
    );
  }

  Map<String, dynamic> aJson() => {
        'fullName': nombre,
        'email': email,
        'nivel': nivel,
        'roles': roles.toList(),
        'modulos': modulosPlan.toList(),
      };
}

/// Carga útil del JWT (no valida la firma: eso lo hace el servidor en cada petición).
Map<String, dynamic> cargaDelToken(String token) {
  final partes = token.split('.');
  if (partes.length != 3) return const {};
  try {
    final carga = jsonDecode(utf8.decode(base64Url.decode(base64Url.normalize(partes[1]))));
    return carga is Map<String, dynamic> ? carga : const {};
  } catch (_) {
    return const {};
  }
}

/// Claim "permisos" del JWT, p. ej. INVENTARIO_CREAR.
Set<String> permisosDelToken(String token) {
  final permisos = cargaDelToken(token)['permisos'];
  return permisos is List ? permisos.map((p) => p.toString()).toSet() : {};
}

/// Si el token ya venció según su claim "exp" (en segundos).
bool tokenVencido(String token, {DateTime? ahora}) {
  final exp = cargaDelToken(token)['exp'];
  if (exp is! num) return true;
  final vence = DateTime.fromMillisecondsSinceEpoch((exp * 1000).toInt(), isUtc: true);
  return !(ahora ?? DateTime.now()).toUtc().isBefore(vence);
}

/// Estado de la sesión de la app. Todo se guarda en el almacenamiento cifrado del dispositivo.
class Sesion extends ChangeNotifier {
  Sesion({FlutterSecureStorage? almacenSeguro}) : _seguro = almacenSeguro ?? const FlutterSecureStorage();

  final FlutterSecureStorage _seguro;

  String servidor = servidorPorDefecto;
  String? token;
  Usuario? usuario;
  Apariencia apariencia = const Apariencia();

  bool get iniciada => token != null && usuario != null;

  ApiCliente get api => ApiCliente(baseUrl: servidor, token: token);

  Future<void> cargar() async {
    try {
      servidor = await _seguro.read(key: 'servidor') ?? servidorPorDefecto;
      final aparienciaGuardada = await _seguro.read(key: 'apariencia');
      if (aparienciaGuardada != null) {
        apariencia = Apariencia.desdeJson(jsonDecode(aparienciaGuardada) as Map<String, dynamic>);
      }
      final guardado = await _seguro.read(key: 'token');
      final datos = await _seguro.read(key: 'usuario');
      if (guardado != null && datos != null && !tokenVencido(guardado)) {
        token = guardado;
        usuario = Usuario.desdeLogin(jsonDecode(datos) as Map<String, dynamic>, guardado);
      }
    } catch (_) {
      // Si el almacén no se puede leer (p. ej. se restauró en otro equipo), se empieza sin sesión.
    }
    notifyListeners();
    if (iniciada) await actualizarApariencia();
  }

  Future<void> iniciar(String servidor, String email, String clave) async {
    final base = servidor.trim().replaceAll(RegExp(r'/+$'), '');
    final respuesta = await ApiCliente(baseUrl: base)
        .post('/api/auth/login', {'email': email.trim(), 'password': clave}) as Map<String, dynamic>;
    final nuevoToken = respuesta['accessToken'] as String;
    final datosUsuario = respuesta['user'] as Map<String, dynamic>;
    this.servidor = base;
    token = nuevoToken;
    usuario = Usuario.desdeLogin(datosUsuario, nuevoToken);
    await _seguro.write(key: 'servidor', value: base);
    await _seguro.write(key: 'token', value: nuevoToken);
    await _seguro.write(key: 'usuario', value: jsonEncode(usuario!.aJson()));
    await actualizarApariencia();
    notifyListeners();
  }

  /// Colores y modo de la personalización de la empresa (los mismos que usa la web).
  Future<void> actualizarApariencia() async {
    try {
      final datos = await api.get('/api/tenant/ui-config');
      if (datos is! Map<String, dynamic>) return;
      apariencia = Apariencia.desdeJson(datos);
      await _seguro.write(key: 'apariencia', value: jsonEncode(apariencia.aJson()));
      notifyListeners();
    } catch (_) {
      // Sin personalización se usa la apariencia por defecto.
    }
  }

  Future<void> cerrar() async {
    final anterior = token;
    if (anterior == null && usuario == null) return;
    token = null;
    usuario = null;
    apariencia = const Apariencia();
    notifyListeners();
    try {
      await _seguro.delete(key: 'token');
      await _seguro.delete(key: 'usuario');
      await _seguro.delete(key: 'apariencia');
    } catch (_) {
      // La sesión en memoria ya se cerró; si el token quedara guardado, el servidor lo revoca
      // abajo y la app lo descarta con el primer 401.
    }
    if (anterior != null && !tokenVencido(anterior)) {
      // Revoca el token en el servidor; si no hay red, igual se cierra la sesión local.
      try {
        await ApiCliente(baseUrl: servidor, token: anterior).post('/api/auth/logout', {});
      } catch (_) {}
    }
  }
}

/// Pone la sesión al alcance de todas las pantallas.
class SesionAlcance extends InheritedNotifier<Sesion> {
  const SesionAlcance({super.key, required Sesion sesion, required super.child}) : super(notifier: sesion);

  /// Para usar en `build`: la pantalla se reconstruye cuando cambia la sesión.
  static Sesion de(BuildContext context) =>
      context.dependOnInheritedWidgetOfExactType<SesionAlcance>()!.notifier!;

  /// Para usar en acciones y en `initState`, sin suscribirse a los cambios.
  static Sesion leer(BuildContext context) => context.getInheritedWidgetOfExactType<SesionAlcance>()!.notifier!;
}
