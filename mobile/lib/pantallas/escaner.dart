import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:image_picker/image_picker.dart';
import 'package:mobile_scanner/mobile_scanner.dart';

/// Abre la cámara y devuelve el primer código de barras o QR leído (de la cámara, de una foto o
/// escrito a mano).
Future<String?> escanearCodigo(BuildContext context) =>
    Navigator.of(context).push<String>(MaterialPageRoute(builder: (_) => const EscanerPantalla()));

/// Pide el código por teclado: sirve cuando la etiqueta está dañada o no hay cámara.
Future<String?> pedirCodigoManual(BuildContext context) =>
    showDialog<String>(context: context, builder: (_) => const _DialogoCodigo());

class EscanerPantalla extends StatefulWidget {
  const EscanerPantalla({super.key});

  @override
  State<EscanerPantalla> createState() => _EscanerPantallaState();
}

class _EscanerPantallaState extends State<EscanerPantalla> {
  final _camara = MobileScannerController(detectionSpeed: DetectionSpeed.noDuplicates);
  bool _leido = false;

  @override
  void dispose() {
    _camara.dispose();
    super.dispose();
  }

  static String? _primerCodigo(BarcodeCapture? captura) => captura?.barcodes
      .map((b) => b.rawValue?.trim())
      .firstWhere((v) => v != null && v.isNotEmpty, orElse: () => null);

  void _entregar(String codigo) {
    if (_leido) return;
    _leido = true;
    HapticFeedback.mediumImpact();
    Navigator.of(context).pop(codigo);
  }

  void _alDetectar(BarcodeCapture captura) {
    final codigo = _primerCodigo(captura);
    if (codigo != null) _entregar(codigo);
  }

  /// Lee el código de una foto de la galería (etiqueta fotografiada o equipo sin cámara útil).
  Future<void> _desdeFoto() async {
    final XFile? foto;
    try {
      foto = await ImagePicker().pickImage(source: ImageSource.gallery);
    } catch (_) {
      _aviso('No se pudo abrir la galería de fotos.');
      return;
    }
    if (foto == null || !mounted) return;
    String? codigo;
    try {
      codigo = _primerCodigo(await _camara.analyzeImage(foto.path));
    } catch (_) {
      codigo = null;
    }
    if (!mounted) return;
    if (codigo == null) {
      HapticFeedback.heavyImpact();
      _aviso('No se encontró ningún código de barras o QR en la foto.');
    } else {
      _entregar(codigo);
    }
  }

  void _aviso(String mensaje) {
    if (!mounted) return;
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(mensaje)));
  }

  Future<void> _escribir() async {
    final codigo = await pedirCodigoManual(context);
    if (codigo != null && mounted) Navigator.of(context).pop(codigo);
  }

  Future<void> _cambiarCamara() async {
    try {
      await _camara.switchCamera();
    } catch (_) {
      _aviso('Este equipo tiene una sola cámara.');
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: Colors.black,
      appBar: AppBar(
        backgroundColor: Colors.black,
        foregroundColor: Colors.white,
        title: const Text('Escanear código'),
        actions: [
          IconButton(
            tooltip: 'Linterna',
            icon: const Icon(Icons.flashlight_on_outlined),
            onPressed: () => _camara.toggleTorch(),
          ),
          IconButton(tooltip: 'Cambiar cámara', icon: const Icon(Icons.cameraswitch_outlined), onPressed: _cambiarCamara),
        ],
      ),
      body: Stack(
        fit: StackFit.expand,
        children: [
          MobileScanner(
            controller: _camara,
            onDetect: _alDetectar,
            errorBuilder: (context, error) => _ErrorCamara(error: error),
          ),
          ValueListenableBuilder(
            valueListenable: _camara,
            builder: (context, estado, _) =>
                estado.error != null ? const SizedBox.shrink() : const IgnorePointer(child: _Visor()),
          ),
          Positioned(
            left: 24,
            right: 24,
            bottom: 24,
            child: SafeArea(
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  const Text(
                    'Apunta al código de barras o QR del artículo',
                    textAlign: TextAlign.center,
                    style: TextStyle(color: Colors.white70),
                  ),
                  const SizedBox(height: 12),
                  Wrap(
                    alignment: WrapAlignment.center,
                    spacing: 12,
                    runSpacing: 8,
                    children: [
                      FilledButton.tonalIcon(
                        onPressed: _escribir,
                        icon: const Icon(Icons.keyboard_outlined),
                        label: const Text('Escribir el código'),
                      ),
                      FilledButton.tonalIcon(
                        onPressed: _desdeFoto,
                        icon: const Icon(Icons.photo_library_outlined),
                        label: const Text('Desde una foto'),
                      ),
                    ],
                  ),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}

/// Marco guía en el centro de la cámara.
class _Visor extends StatelessWidget {
  const _Visor();

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Container(
        width: 260,
        height: 180,
        decoration: BoxDecoration(
          border: Border.all(color: Colors.white, width: 3),
          borderRadius: BorderRadius.circular(16),
        ),
      ),
    );
  }
}

class _ErrorCamara extends StatelessWidget {
  const _ErrorCamara({required this.error});

  final MobileScannerException error;

  @override
  Widget build(BuildContext context) {
    final mensaje = switch (error.errorCode) {
      MobileScannerErrorCode.permissionDenied =>
        'La app no tiene permiso para usar la cámara. Actívalo en los ajustes del teléfono, escribe el código '
            'o léelo desde una foto.',
      MobileScannerErrorCode.unsupported =>
        'Este dispositivo no tiene una cámara compatible. Escribe el código o léelo desde una foto.',
      _ => 'No se pudo abrir la cámara. Escribe el código, léelo desde una foto o vuelve a intentarlo.',
    };
    return ColoredBox(
      color: Colors.black,
      child: Center(
        child: Padding(
          padding: const EdgeInsets.all(32),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const Icon(Icons.no_photography_outlined, color: Colors.white70, size: 48),
              const SizedBox(height: 12),
              Text(mensaje, textAlign: TextAlign.center, style: const TextStyle(color: Colors.white)),
            ],
          ),
        ),
      ),
    );
  }
}

class _DialogoCodigo extends StatefulWidget {
  const _DialogoCodigo();

  @override
  State<_DialogoCodigo> createState() => _DialogoCodigoState();
}

class _DialogoCodigoState extends State<_DialogoCodigo> {
  final _texto = TextEditingController();

  @override
  void dispose() {
    _texto.dispose();
    super.dispose();
  }

  void _aceptar() {
    final codigo = _texto.text.trim();
    if (codigo.isNotEmpty) Navigator.of(context).pop(codigo);
  }

  @override
  Widget build(BuildContext context) {
    return AlertDialog(
      title: const Text('Código del artículo'),
      content: TextField(
        controller: _texto,
        autofocus: true,
        // Un código no es una palabra: sin autocorrección ni sugerencias del teclado.
        autocorrect: false,
        enableSuggestions: false,
        decoration: const InputDecoration(hintText: 'Ej.: MP-001'),
        onSubmitted: (_) => _aceptar(),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.of(context).pop(), child: const Text('Cancelar')),
        FilledButton(onPressed: _aceptar, child: const Text('Buscar')),
      ],
    );
  }
}
