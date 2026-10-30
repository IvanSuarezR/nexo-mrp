import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

/// Azul de la marca, el mismo primario de la web.
const colorMarca = Color(0xFF2563EB);

/// Azul noche de la portada de la web: fondo de la cabecera y del inicio de sesión.
const colorNoche = Color(0xFF0B1120);

/// Apariencia que define la empresa en su personalización: colores, modo, logo y nombre.
class Apariencia {
  const Apariencia({
    this.colorPrimario = colorMarca,
    this.colorSecundario = const Color(0xFF0F172A),
    this.colorAcento = const Color(0xFFF59E0B),
    this.oscuro = false,
    this.nombreEmpresa,
    this.logo,
  });

  final Color colorPrimario;

  /// Color del menú de la empresa en la web; en la app, el de la cabecera.
  final Color colorSecundario;
  final Color colorAcento;

  /// Modo que eligió la empresa; cada persona puede elegir otro en Ajustes.
  final bool oscuro;
  final String? nombreEmpresa;
  final Uint8List? logo;

  factory Apariencia.desdeJson(Map<String, dynamic> json, {Uint8List? logo}) => Apariencia(
    colorPrimario: colorDeHex(json['colorPrimario']?.toString()) ?? colorMarca,
    colorSecundario: colorDeHex(json['colorSecundario']?.toString()) ?? const Color(0xFF0F172A),
    colorAcento: colorDeHex(json['colorAcento']?.toString()) ?? const Color(0xFFF59E0B),
    oscuro: json['modoTema'] == 'OSCURO',
    nombreEmpresa: json['nombreEmpresa']?.toString(),
    logo: logo,
  );

  Map<String, dynamic> aJson() => {
    'colorPrimario': hexDe(colorPrimario),
    'colorSecundario': hexDe(colorSecundario),
    'colorAcento': hexDe(colorAcento),
    'modoTema': oscuro ? 'OSCURO' : 'CLARO',
    if (nombreEmpresa != null) 'nombreEmpresa': nombreEmpresa,
  };
}

/// "#RRGGBB" de un color.
String hexDe(Color color) => '#${(color.toARGB32() & 0xFFFFFF).toRadixString(16).padLeft(6, '0')}';

/// Convierte "#RRGGBB" en un color; null si el texto no es válido.
Color? colorDeHex(String? hex) {
  if (hex == null || !RegExp(r'^#[0-9A-Fa-f]{6}$').hasMatch(hex)) return null;
  return Color(0xFF000000 | int.parse(hex.substring(1), radix: 16));
}

/// Hora e íconos de la barra de estado legibles sobre [fondo]: claros sobre colores oscuros y al revés.
SystemUiOverlayStyle estiloBarraSobre(Color fondo) {
  final fondoClaro = ThemeData.estimateBrightnessForColor(fondo) == Brightness.light;
  return SystemUiOverlayStyle(
    statusBarColor: Colors.transparent,
    statusBarIconBrightness: fondoClaro ? Brightness.dark : Brightness.light,
    statusBarBrightness: fondoClaro ? Brightness.light : Brightness.dark,
  );
}

/// Apariencia que elige cada persona: la de su empresa, claro, oscuro o la del teléfono.
enum TemaPropio {
  empresa('EMPRESA', 'Como la empresa'),
  claro('CLARO', 'Claro'),
  oscuro('OSCURO', 'Oscuro'),
  sistema('SISTEMA', 'Según el teléfono');

  const TemaPropio(this.codigo, this.etiqueta);

  final String codigo;
  final String etiqueta;

  static TemaPropio desdeCodigo(String? codigo) =>
      TemaPropio.values.firstWhere((t) => t.codigo == codigo, orElse: () => TemaPropio.empresa);

  /// Modo de la app según esta elección y el modo de la empresa.
  ThemeMode modo(Apariencia apariencia) => switch (this) {
    TemaPropio.claro => ThemeMode.light,
    TemaPropio.oscuro => ThemeMode.dark,
    TemaPropio.sistema => ThemeMode.system,
    TemaPropio.empresa => apariencia.oscuro ? ThemeMode.dark : ThemeMode.light,
  };
}

ThemeData temaDe(Apariencia apariencia, Brightness brillo) {
  final oscuro = brillo == Brightness.dark;
  // "fidelity" conserva el tono del color elegido en vez de apagarlo.
  final base = ColorScheme.fromSeed(
    seedColor: apariencia.colorPrimario,
    brightness: brillo,
    dynamicSchemeVariant: DynamicSchemeVariant.fidelity,
  );
  // Las superficies siguen la paleta de la web (#eef2f7 / #0b1120) para que la app se sienta igual.
  final esquema = base.copyWith(
    surface: oscuro ? const Color(0xFF0B1120) : const Color(0xFFF4F6FA),
    surfaceContainerLowest: oscuro ? const Color(0xFF0B1120) : Colors.white,
    surfaceContainerLow: oscuro ? const Color(0xFF111A2E) : Colors.white,
    surfaceContainer: oscuro ? const Color(0xFF111A2E) : Colors.white,
    surfaceContainerHigh: oscuro ? const Color(0xFF162036) : const Color(0xFFF8FAFC),
    surfaceContainerHighest: oscuro ? const Color(0xFF1C2842) : const Color(0xFFEEF2F7),
    outlineVariant: oscuro ? const Color(0xFF23304A) : const Color(0xFFE2E8F0),
  );
  final redondeo = BorderRadius.circular(14);
  return ThemeData(
    colorScheme: esquema,
    useMaterial3: true,
    // Material 3 deja labelSmall (insignias) en 11 sp; 12 sp es el mínimo legible del proyecto.
    textTheme: const TextTheme(labelSmall: TextStyle(fontSize: 12)),
    scaffoldBackgroundColor: esquema.surface,
    appBarTheme: AppBarTheme(
      centerTitle: false,
      backgroundColor: esquema.surface,
      foregroundColor: esquema.onSurface,
      surfaceTintColor: Colors.transparent,
      titleTextStyle: TextStyle(fontSize: 20, fontWeight: FontWeight.w700, color: esquema.onSurface),
    ),
    cardTheme: CardThemeData(
      elevation: 0,
      margin: EdgeInsets.zero,
      color: esquema.surfaceContainerLow,
      shape: RoundedRectangleBorder(
        borderRadius: redondeo,
        side: BorderSide(color: esquema.outlineVariant),
      ),
    ),
    inputDecorationTheme: InputDecorationTheme(
      filled: true,
      fillColor: esquema.surfaceContainerLow,
      border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
      enabledBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(12),
        borderSide: BorderSide(color: esquema.outlineVariant),
      ),
      focusedBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(12),
        borderSide: BorderSide(color: esquema.primary, width: 2),
      ),
    ),
    filledButtonTheme: FilledButtonThemeData(
      style: FilledButton.styleFrom(
        minimumSize: const Size(64, 48),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
        textStyle: const TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
      ),
    ),
    outlinedButtonTheme: OutlinedButtonThemeData(
      style: OutlinedButton.styleFrom(
        minimumSize: const Size(64, 48),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
      ),
    ),
    navigationBarTheme: NavigationBarThemeData(
      backgroundColor: esquema.surfaceContainerLow,
      indicatorColor: esquema.primaryContainer,
      surfaceTintColor: Colors.transparent,
      labelTextStyle: WidgetStatePropertyAll(
        TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: esquema.onSurface),
      ),
    ),
    chipTheme: ChipThemeData(shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(999))),
    bottomSheetTheme: const BottomSheetThemeData(
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.vertical(top: Radius.circular(20))),
    ),
    snackBarTheme: const SnackBarThemeData(behavior: SnackBarBehavior.floating),
  );
}
