import 'dart:async';
import 'dart:convert';

import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';

import '../tema.dart';
import 'api.dart';
import 'avisos.dart';

/// Servidores conocidos. En el emulador o en un teléfono por cable, `adb reverse tcp:8080 tcp:8080`
/// expone el backend local en 127.0.0.1.
const servidorLocal = 'http://127.0.0.1:8080';
const servidorNube = 'https://nexomrp-backend-fetez4wexa-uc.a.run.app';

/// Backend al que se conecta la app. No se elige en pantalla: se decide al compilar.
/// Las compilaciones de desarrollo usan el backend local y las de distribución, la nube; para
/// probar un APK contra otro backend: `flutter build apk --dart-define=API_URL=http://...`.
const servidorApi = String.fromEnvironment('API_URL', defaultValue: kDebugMode ? servidorLocal : servidorNube);

/// Usuario autenticado con lo que decide qué ve en la app: roles, permisos y módulos del plan.
class Usuario {
  Usuario({
    required this.nombre,
    required this.email,
    required this.nivel,
    required this.roles,
    required this.permisos,
    required this.modulosPlan,
    this.tema = 'EMPRESA',
  });

  final String nombre;
  final String email;

  /// SUPER_ADMIN, ADMIN o USUARIO.
  final String nivel;
  final Set<String> roles;
  final Set<String> permisos;
  final Set<String> modulosPlan;

  /// Apariencia que la persona eligió en la web o en la app (EMPRESA, CLARO, OSCURO o SISTEMA).
  final String tema;

  bool get esSuperAdmin => nivel == 'SUPER_ADMIN' || roles.contains('SUPER_ADMIN');
  bool get esAdmin => roles.contains('ADMINISTRADOR');

  String get nivelEtiqueta => switch (nivel) {
    'SUPER_ADMIN' => 'Super Admin',
    'ADMIN' => 'Admin',
    _ => 'Usuario',
  };

  String get primerNombre => nombre.trim().split(' ').first;

  String get iniciales {
    final partes = nombre.trim().split(RegExp(r'\s+')).where((p) => p.isNotEmpty).toList();
    if (partes.isEmpty) return '?';
    return (partes.first[0] + (partes.length > 1 ? partes[1][0] : '')).toUpperCase();
  }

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
      tema: (usuario['tema'] ?? 'EMPRESA').toString(),
    );
  }

  Map<String, dynamic> aJson() => {
    'fullName': nombre,
    'email': email,
    'nivel': nivel,
    'roles': roles.toList(),
    'modulos': modulosPlan.toList(),
    'tema': tema,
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
  Sesion({FlutterSecureStorage? almacenSeguro, this.servidor = servidorApi})
    : _seguro = almacenSeguro ?? const FlutterSecureStorage();

  final FlutterSecureStorage _seguro;

  /// Backend de esta compilación (ver [servidorApi]).
  final String servidor;
  String? token;
  Usuario? usuario;
  Apariencia apariencia = const Apariencia();

  /// Apariencia propia: se guarda en el teléfono y en la cuenta (la comparte con la web).
  TemaPropio temaPropio = TemaPropio.empresa;

  /// HU-46: si este teléfono recibe los avisos push de la cuenta. Encendido salvo que la persona lo apague.
  bool avisosEncendidos = true;

  /// Último resultado al registrar el teléfono para avisos (null mientras no se intentó).
  EstadoAvisos? estadoAvisos;

  /// Si la cuenta recibe alertas: módulo del plan y permiso de notificaciones.
  /// Ve las alertas: los avisos que le llegan son de su rol (stock, MRP, compras), y "Ver" abre Alertas.
  bool get puedeRecibirAvisos =>
      usuario != null && usuario!.tieneModulo('NOTIFICACIONES') && usuario!.tienePermiso('NOTIFICACIONES_CONSULTAR');

  /// El plan de la empresa incluye avisos: el teléfono se registra para cualquier cuenta, como en cualquier app.
  /// El Super Admin no tiene plan: recibe los avisos de la plataforma (pagos por verificar, empresas nuevas).
  bool get planConAvisos => usuario != null && (usuario!.esSuperAdmin || usuario!.tieneModulo('NOTIFICACIONES'));

  /// Dónde se registra el teléfono de esta cuenta.
  String get rutaAvisos => usuario?.esSuperAdmin == true ? Avisos.rutaPlataforma : Avisos.rutaEmpresa;

  bool get iniciada => token != null && usuario != null;

  ThemeMode get modoTema => temaPropio.modo(apariencia);

  ApiCliente get api => ApiCliente(baseUrl: servidor, token: token);

  Future<void> cargar() async {
    try {
      // Versiones anteriores guardaban el servidor elegido en pantalla; ya no se usa.
      await _seguro.delete(key: 'servidor');
      temaPropio = TemaPropio.desdeCodigo(await _seguro.read(key: 'tema'));
      avisosEncendidos = (await _seguro.read(key: 'avisos')) != 'no';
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
    if (iniciada) {
      await actualizarApariencia();
      unawaited(sincronizarAvisos());
    }
  }

  Future<void> iniciar(String email, String clave) async {
    final respuesta = await ApiCliente(
      baseUrl: servidor,
    ).post('/api/auth/login', {'email': email.trim(), 'password': clave}) as Map<String, dynamic>;
    final nuevoToken = respuesta['accessToken'] as String;
    final datosUsuario = respuesta['user'] as Map<String, dynamic>;
    token = nuevoToken;
    usuario = Usuario.desdeLogin(datosUsuario, nuevoToken);
    temaPropio = TemaPropio.desdeCodigo(usuario!.tema);
    await _seguro.write(key: 'token', value: nuevoToken);
    await _seguro.write(key: 'usuario', value: jsonEncode(usuario!.aJson()));
    await _seguro.write(key: 'tema', value: temaPropio.codigo);
    await actualizarApariencia();
    notifyListeners();
    // El registro del teléfono no demora la entrada: si Firebase tarda, se termina en segundo plano.
    unawaited(sincronizarAvisos());
  }

  /// Registra el teléfono para recibir los avisos de esta cuenta, si la persona no los apagó.
  Future<EstadoAvisos?> sincronizarAvisos() async {
    // Al entrar, Android pregunta si la app puede mostrar notificaciones (una sola vez); no hay que ir a Ajustes.
    if (!iniciada || !avisosEncendidos || !planConAvisos) return null;
    try {
      estadoAvisos = await Avisos.instancia.activar(api, ruta: rutaAvisos);
    } on ApiError catch (e) {
      estadoAvisos = EstadoAvisos(telefonoListo: true, permitidos: true, mensaje: e.mensaje);
    } catch (_) {
      estadoAvisos = const EstadoAvisos(
        telefonoListo: false,
        permitidos: false,
        mensaje: 'No se pudo preparar el teléfono para recibir avisos.',
      );
    }
    notifyListeners();
    return estadoAvisos;
  }

  /// Enciende o apaga los avisos push en este teléfono.
  Future<EstadoAvisos?> cambiarAvisos(bool encendidos) async {
    avisosEncendidos = encendidos;
    notifyListeners();
    try {
      await _seguro.write(key: 'avisos', value: encendidos ? 'si' : 'no');
    } catch (_) {}
    if (encendidos) return sincronizarAvisos();
    await Avisos.instancia.desactivar(api, ruta: rutaAvisos);
    estadoAvisos = null;
    notifyListeners();
    return null;
  }

  /// Cambia la apariencia al instante y la guarda en el teléfono y en la cuenta.
  Future<void> cambiarTema(TemaPropio tema) async {
    temaPropio = tema;
    notifyListeners();
    try {
      await _seguro.write(key: 'tema', value: tema.codigo);
    } catch (_) {}
    if (!iniciada) return;
    try {
      await api.put('/api/auth/me/preferencias', {'tema': tema.codigo});
    } catch (_) {
      // Sin conexión vale en este teléfono; la próxima elección se vuelve a guardar en la cuenta.
    }
  }

  /// Colores, modo, nombre y logo de la empresa (los mismos que usa la web).
  Future<void> actualizarApariencia() async {
    try {
      final datos = await api.get('/api/tenant/ui-config');
      if (datos is! Map<String, dynamic>) return;
      Uint8List? logo;
      if (datos['logoDisponible'] == true) {
        try {
          logo = await api.getBytes('/api/tenant/ui-config/logo');
        } catch (_) {
          logo = apariencia.logo;
        }
      }
      apariencia = Apariencia.desdeJson(datos, logo: logo);
      await _seguro.write(key: 'apariencia', value: jsonEncode(apariencia.aJson()));
      notifyListeners();
    } catch (_) {
      // Sin personalización se usa la apariencia por defecto.
    }
  }

  Future<void> cerrar() async {
    final anterior = token;
    if (anterior == null && usuario == null) return;
    final rutaAnterior = rutaAvisos;
    unawaited(Avisos.instancia.limpiarBandeja());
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
      // Este teléfono deja de recibir los avisos de la cuenta que salió.
      await Avisos.instancia.desactivar(ApiCliente(baseUrl: servidor, token: anterior), ruta: rutaAnterior);
      estadoAvisos = null;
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
  static Sesion de(BuildContext context) => context.dependOnInheritedWidgetOfExactType<SesionAlcance>()!.notifier!;

  /// Para usar en acciones y en `initState`, sin suscribirse a los cambios.
  static Sesion leer(BuildContext context) => context.getInheritedWidgetOfExactType<SesionAlcance>()!.notifier!;
}
