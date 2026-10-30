import 'dart:convert';

import 'package:flutter/services.dart';

import 'servicios/sesion.dart';

/// Tema de la guía de ayuda: una tarea con sus pasos, tomados del manual de usuario.
class TemaGuia {
  TemaGuia.desdeJson(Map<String, dynamic> json)
      : id = json['id'] as String,
        titulo = json['titulo'] as String,
        preguntas = _textos(json['preguntas']),
        claves = _textos(json['claves']).map(normalizar).toSet(),
        pasos = _textos(json['pasos']),
        pantalla = json['pantalla'] as String?,
        enLaWeb = json['web'] == true,
        vinetas = json['vinetas'] == true,
        sugerido = json['sugerido'] == true,
        permisos = _textos(json['permisos']),
        modulo = json['modulo'] as String?,
        alcance = (json['alcance'] ?? 'empresa') as String;

  final String id;
  final String titulo;

  /// Cómo lo suele preguntar la gente; también son las sugerencias de la pantalla.
  final List<String> preguntas;
  final Set<String> claves;
  final List<String> pasos;

  /// Pantalla de la app que abre el botón de la respuesta (null si es una tarea de la web).
  final String? pantalla;
  final bool enLaWeb;

  /// Los pasos son una lista de puntos y no una secuencia.
  final bool vinetas;

  /// Se ofrece siempre entre las sugerencias de la bienvenida.
  final bool sugerido;
  final List<String> permisos;
  final String? modulo;

  /// empresa (cualquier usuario de una empresa), admin (Admin de la empresa), plataforma
  /// (Super Admin), gestion (Admin o Super Admin) o todos.
  final String alcance;

  static List<String> _textos(dynamic valor) => ((valor as List?) ?? const []).map((v) => '$v').toList();

  /// Mismo criterio que el menú: el nivel, los permisos del rol y los módulos del plan.
  bool disponiblePara(Usuario usuario) {
    final nivelValido = switch (alcance) {
      'todos' => true,
      'plataforma' => usuario.esSuperAdmin,
      'gestion' => usuario.esSuperAdmin || usuario.esAdmin,
      'admin' => !usuario.esSuperAdmin && usuario.esAdmin,
      _ => !usuario.esSuperAdmin,
    };
    if (!nivelValido) return false;
    if (modulo != null && !usuario.tieneModulo(modulo!)) return false;
    return permisos.every(usuario.tienePermiso);
  }
}

/// Minúsculas, sin tildes ni signos: "¿Cómo registro una ENTRADA?" → "como registro una entrada".
String normalizar(String texto) {
  const tildes = {'á': 'a', 'é': 'e', 'í': 'i', 'ó': 'o', 'ú': 'u', 'ü': 'u', 'ñ': 'n'};
  final minusculas = texto.toLowerCase().split('').map((c) => tildes[c] ?? c).join();
  return minusculas.replaceAll(RegExp(r'[^a-z0-9]+'), ' ').trim();
}

/// Palabras que no ayudan a distinguir un tema de otro.
const _vacias = {
  'a', 'al', 'como', 'con', 'cual', 'cuales', 'de', 'del', 'donde', 'el', 'en', 'es', 'esta', 'este',
  'hacer', 'hago', 'la', 'las', 'le', 'lo', 'los', 'me', 'mi', 'mis', 'necesito', 'o', 'para', 'por',
  'puedo', 'que', 'quiero', 'se', 'si', 'su', 'sus', 'tengo', 'te', 'tu', 'tus', 'un', 'una', 'uno',
  'unos', 'unas', 'y', 'ver', 'veo',
};

Set<String> palabras(String texto) =>
    normalizar(texto).split(' ').where((p) => p.isNotEmpty && !_vacias.contains(p)).toSet();

/// Dos palabras coinciden si son iguales o comparten la raíz: "registro" y "registrar",
/// "pedidos" y "pedido", "creo" y "crear".
bool coinciden(String a, String b) {
  if (a == b) return true;
  final menor = a.length < b.length ? a.length : b.length;
  if (menor < 4) return false;
  // Dos palabras cortas del mismo largo que solo difieren al final son distintas: "logo" no es "logs".
  if (a.length == b.length && menor <= 4) return false;
  var comun = 0;
  while (comun < menor && a[comun] == b[comun]) {
    comun++;
  }
  final minimo = (menor * 3 / 4).ceil();
  return comun >= (minimo < 3 ? 3 : minimo);
}

/// La guía de ayuda: los temas del manual que la app sabe responder.
class Guia {
  Guia(this.temas) {
    for (final tema in temas) {
      for (final clave in tema.claves) {
        _frecuencia[clave] = (_frecuencia[clave] ?? 0) + 1;
      }
    }
  }

  factory Guia.desdeJson(String texto) {
    final datos = jsonDecode(texto) as Map<String, dynamic>;
    return Guia([
      for (final tema in datos['temas'] as List) TemaGuia.desdeJson(tema as Map<String, dynamic>),
    ]);
  }

  static Future<Guia> cargar() async => Guia.desdeJson(await rootBundle.loadString('assets/guia.json'));

  final List<TemaGuia> temas;

  /// En cuántos temas aparece cada palabra clave.
  final _frecuencia = <String, int>{};

  /// Una clave vale más cuanto menos temas la usan: "entrada" distingue un tema; "crear", no.
  int _peso(String clave) {
    final temasConClave = _frecuencia[clave] ?? 1;
    return temasConClave <= 2 ? 3 : (temasConClave <= 4 ? 2 : 1);
  }

  List<TemaGuia> disponibles(Usuario usuario) => temas.where((t) => t.disponiblePara(usuario)).toList();

  /// Preguntas de ejemplo para empezar: las de los primeros temas del usuario y las de los temas
  /// sugeridos.
  List<String> sugerencias(Usuario usuario, {int primeros = 5}) {
    final suyos = disponibles(usuario);
    return [
      ...suyos.where((t) => !t.sugerido).take(primeros),
      ...suyos.where((t) => t.sugerido),
    ].map((t) => t.preguntas.first).toList();
  }

  /// Temas que responden la pregunta, del más al menos pertinente, entre los que el usuario puede
  /// usar. Cada palabra de la pregunta suma el peso de la clave con la que coincide y uno más si
  /// también está en el título o en las preguntas de ejemplo. Un tema solo responde si coincide
  /// en alguna clave que lo distinga o si la pregunta es una de sus preguntas de ejemplo. Primero va
  /// el que explica más palabras de la pregunta (como en el servidor): en "¿cómo cambio el logo?",
  /// el de personalizar y no el de la contraseña.
  List<TemaGuia> buscar(String pregunta, Usuario usuario, {int maximo = 3}) {
    final consulta = palabras(pregunta);
    if (consulta.isEmpty) return const [];
    final exacta = normalizar(pregunta);
    final puntajes = <TemaGuia, int>{};
    final cubiertas = <TemaGuia, int>{};
    for (final tema in disponibles(usuario)) {
      final delTexto = {...palabras(tema.titulo), ...tema.preguntas.expand(palabras)};
      final esEjemplo = tema.preguntas.any((p) => normalizar(p) == exacta);
      var puntaje = esEjemplo ? 10 : 0;
      var distingue = esEjemplo;
      var explicadas = 0;
      for (final palabra in consulta) {
        var peso = 0;
        for (final clave in tema.claves) {
          if (coinciden(palabra, clave) && _peso(clave) > peso) peso = _peso(clave);
        }
        if (peso >= 2) distingue = true;
        final enElTexto = delTexto.any((t) => coinciden(palabra, t));
        puntaje += peso + (enElTexto ? 1 : 0);
        if (peso > 0 || enElTexto) explicadas++;
      }
      if (distingue) {
        puntajes[tema] = puntaje;
        cubiertas[tema] = explicadas;
      }
    }
    // A igual cobertura gana el de más puntaje y, a igual puntaje, el que aparece antes en la guía
    // (primero las tareas del celular).
    final orden = puntajes.keys.toList()
      ..sort((a, b) {
        final porCobertura = cubiertas[b]!.compareTo(cubiertas[a]!);
        if (porCobertura != 0) return porCobertura;
        final porPuntaje = puntajes[b]!.compareTo(puntajes[a]!);
        return porPuntaje != 0 ? porPuntaje : temas.indexOf(a).compareTo(temas.indexOf(b));
      });
    return orden.take(maximo).toList();
  }
}
