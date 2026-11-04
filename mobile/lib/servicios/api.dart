import 'dart:async';
import 'dart:convert';
import 'dart:typed_data';

import 'package:http/http.dart' as http;

/// Error de la API con el mensaje que devuelve el servidor, listo para mostrar.
class ApiError implements Exception {
  ApiError(this.mensaje, {this.estado});

  final String mensaje;
  final int? estado;

  bool get sinSesion => estado == 401;

  @override
  String toString() => mensaje;
}

/// Cliente HTTP del backend de NexoMRP. Agrega el token y traduce los errores.
class ApiCliente {
  ApiCliente({required this.baseUrl, this.token, http.Client? cliente, this.espera = esperaServidor})
      : _http = cliente ?? http.Client();

  /// Sin uso, la nube apaga el backend: despertarlo toma hasta 25 s, y una pregunta al asistente
  /// con IA puede tardar otro tanto. Sin red, la petición falla enseguida y no llega a esperar.
  static const esperaServidor = Duration(seconds: 45);
  static const _sinConexion = 'No hay conexión con el servidor. Revisa tu conexión a internet.';
  static const _sinRespuesta = 'El servidor no respondió a tiempo. Inténtalo de nuevo en unos segundos.';

  final String baseUrl;
  String? token;
  final Duration espera;
  final http.Client _http;

  Map<String, String> get _cabeceras => {
        'Content-Type': 'application/json',
        'Accept': 'application/json',
        if (token != null) 'Authorization': 'Bearer $token',
      };

  Future<dynamic> get(String ruta) => _enviar(() => _http.get(_uri(ruta), headers: _cabeceras));

  Future<dynamic> post(String ruta, Map<String, dynamic> cuerpo) =>
      _enviar(() => _http.post(_uri(ruta), headers: _cabeceras, body: jsonEncode(cuerpo)));

  Future<dynamic> put(String ruta, Map<String, dynamic> cuerpo) =>
      _enviar(() => _http.put(_uri(ruta), headers: _cabeceras, body: jsonEncode(cuerpo)));

  Future<dynamic> patch(String ruta, [Map<String, dynamic>? cuerpo]) => _enviar(() =>
      _http.patch(_uri(ruta), headers: _cabeceras, body: cuerpo == null ? null : jsonEncode(cuerpo)));

  /// Contenido binario (por ejemplo, el logo de la empresa).
  Future<Uint8List> getBytes(String ruta) async {
    final http.Response respuesta;
    try {
      respuesta = await _http
          .get(_uri(ruta), headers: {if (token != null) 'Authorization': 'Bearer $token'})
          .timeout(espera);
    } on TimeoutException {
      throw ApiError(_sinRespuesta);
    } catch (_) {
      throw ApiError(_sinConexion);
    }
    if (respuesta.statusCode >= 200 && respuesta.statusCode < 300) return respuesta.bodyBytes;
    throw ApiError(_mensaje(respuesta.statusCode, utf8.decode(respuesta.bodyBytes, allowMalformed: true)),
        estado: respuesta.statusCode);
  }

  Future<dynamic> delete(String ruta) => _enviar(() => _http.delete(_uri(ruta), headers: _cabeceras));

  Uri _uri(String ruta) => Uri.parse('$baseUrl$ruta');

  Future<dynamic> _enviar(Future<http.Response> Function() peticion) async {
    final http.Response respuesta;
    try {
      respuesta = await peticion().timeout(espera);
    } on TimeoutException {
      throw ApiError(_sinRespuesta);
    } catch (_) {
      throw ApiError(_sinConexion);
    }
    final texto = utf8.decode(respuesta.bodyBytes);
    if (respuesta.statusCode >= 200 && respuesta.statusCode < 300) {
      return texto.isEmpty ? null : jsonDecode(texto);
    }
    throw ApiError(_mensaje(respuesta.statusCode, texto), estado: respuesta.statusCode);
  }

  static String _mensaje(int estado, String texto) {
    try {
      final cuerpo = jsonDecode(texto);
      if (cuerpo is Map && (cuerpo['message'] ?? cuerpo['detail']) is String) {
        final mensaje = (cuerpo['message'] ?? cuerpo['detail']) as String;
        final detalles = cuerpo['details'];
        // Los errores de validación traen el campo que falló en "details".
        return detalles is List && detalles.isNotEmpty ? '$mensaje: ${detalles.join('; ')}' : mensaje;
      }
    } catch (_) {}
    return switch (estado) {
      401 => 'Tu sesión expiró o las credenciales no son válidas.',
      402 => 'La suscripción de tu empresa no está activa.',
      403 => 'No tienes permiso para esta operación.',
      404 => 'No se encontró lo que buscas.',
      _ => 'El servidor respondió con un error ($estado).',
    };
  }
}
