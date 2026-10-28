import 'package:flutter/material.dart';

/// Azul de la marca, el mismo primario de la web.
const colorMarca = Color(0xFF2563EB);

/// Apariencia que define la empresa en su personalización (color primario y modo claro u oscuro).
class Apariencia {
  const Apariencia({this.colorPrimario = colorMarca, this.oscuro = false});

  final Color colorPrimario;
  final bool oscuro;

  ThemeMode get modo => oscuro ? ThemeMode.dark : ThemeMode.light;

  factory Apariencia.desdeJson(Map<String, dynamic> json) => Apariencia(
        colorPrimario: colorDeHex(json['colorPrimario']?.toString()) ?? colorMarca,
        oscuro: json['modoTema'] == 'OSCURO',
      );

  Map<String, dynamic> aJson() => {
        'colorPrimario': '#${(colorPrimario.toARGB32() & 0xFFFFFF).toRadixString(16).padLeft(6, '0')}',
        'modoTema': oscuro ? 'OSCURO' : 'CLARO',
      };
}

/// Convierte "#RRGGBB" en un color; null si el texto no es válido.
Color? colorDeHex(String? hex) {
  if (hex == null || !RegExp(r'^#[0-9A-Fa-f]{6}$').hasMatch(hex)) return null;
  return Color(0xFF000000 | int.parse(hex.substring(1), radix: 16));
}

ThemeData temaDe(Apariencia apariencia, Brightness brillo) {
  // "fidelity" conserva el tono del color elegido en vez de apagarlo.
  final esquema = ColorScheme.fromSeed(
    seedColor: apariencia.colorPrimario,
    brightness: brillo,
    dynamicSchemeVariant: DynamicSchemeVariant.fidelity,
  );
  return ThemeData(
    colorScheme: esquema,
    useMaterial3: true,
    appBarTheme: AppBarTheme(
      centerTitle: false,
      backgroundColor: esquema.surface,
      foregroundColor: esquema.onSurface,
      surfaceTintColor: Colors.transparent,
    ),
    cardTheme: CardThemeData(
      elevation: 0,
      margin: EdgeInsets.zero,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(12),
        side: BorderSide(color: esquema.outlineVariant),
      ),
    ),
    inputDecorationTheme: const InputDecorationTheme(border: OutlineInputBorder()),
    snackBarTheme: const SnackBarThemeData(behavior: SnackBarBehavior.floating),
  );
}
