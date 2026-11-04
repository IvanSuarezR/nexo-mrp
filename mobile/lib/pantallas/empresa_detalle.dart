import 'package:flutter/material.dart';

import '../modelos.dart';
import '../servicios/api.dart';
import '../servicios/sesion.dart';
import '../widgets/comunes.dart';

const _rutaTenants = '/api/saas/superadmin/tenants';
const _largoClave = 8;

String? _obligatorio(String? valor) => (valor == null || valor.trim().isEmpty) ? 'Este dato es obligatorio.' : null;

String? _correo(String? valor) {
  final texto = valor?.trim() ?? '';
  return RegExp(r'^[^@\s]+@[^@\s]+\.[^@\s]+$').hasMatch(texto) ? null : 'Escribe un correo válido.';
}

String? _clave(String? valor) => (valor?.length ?? 0) < _largoClave ? 'Debe tener al menos $_largoClave caracteres.' : null;

/// Alta de una empresa con su Admin, sin pasar por un pago.
class NuevaEmpresaPantalla extends StatefulWidget {
  const NuevaEmpresaPantalla({super.key});

  @override
  State<NuevaEmpresaPantalla> createState() => _NuevaEmpresaPantallaState();
}

class _NuevaEmpresaPantallaState extends State<NuevaEmpresaPantalla> {
  final _formulario = GlobalKey<FormState>();
  final _razon = TextEditingController();
  final _nit = TextEditingController();
  final _ciudad = TextEditingController();
  final _nombre = TextEditingController();
  final _apellido = TextEditingController();
  final _email = TextEditingController();
  final _clave2 = TextEditingController();
  final _motivo = TextEditingController();
  List<Map<String, dynamic>>? _planes;
  int? _plan;
  bool _guardando = false;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => _cargarPlanes());
  }

  @override
  void dispose() {
    for (final c in [_razon, _nit, _ciudad, _nombre, _apellido, _email, _clave2, _motivo]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _cargarPlanes() async {
    try {
      final datos = await SesionAlcance.leer(context).api.get('/api/saas/superadmin/planes') as List;
      if (!mounted) return;
      setState(() {
        _planes = datos.cast<Map<String, dynamic>>().where((p) => p['activo'] == true).toList();
        _plan = _planes!.isEmpty ? null : _planes!.first['id'] as int;
      });
    } on ApiError catch (e) {
      if (mounted) mostrarError(context, e);
    }
  }

  Future<void> _guardar() async {
    if (!_formulario.currentState!.validate() || _plan == null) return;
    setState(() => _guardando = true);
    try {
      final creada = await SesionAlcance.leer(context).api.post('/api/saas/superadmin/empresas', {
        'razonSocial': _razon.text.trim(),
        'nit': _nit.text.trim(),
        'ciudad': _ciudad.text.trim(),
        'planId': _plan,
        'periodicidad': 'MENSUAL',
        'adminNombre': _nombre.text.trim(),
        'adminApellido': _apellido.text.trim(),
        'adminEmail': _email.text.trim(),
        'adminPassword': _clave2.text,
        'motivo': _motivo.text.trim(),
      }) as Map<String, dynamic>;
      if (!mounted) return;
      avisar(context, 'Empresa ${(creada['resumen'] as Map)['razonSocial']} creada.');
      Navigator.of(context).pop(true);
    } on ApiError catch (e) {
      if (mounted) mostrarError(context, e);
    } finally {
      if (mounted) setState(() => _guardando = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    const separacion = SizedBox(height: 12);
    return Scaffold(
      appBar: AppBar(title: const Text('Nueva empresa')),
      body: Form(
        key: _formulario,
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            TextFormField(controller: _razon, decoration: const InputDecoration(labelText: 'Razón social'), validator: _obligatorio),
            separacion,
            TextFormField(controller: _nit, decoration: const InputDecoration(labelText: 'NIT'), validator: _obligatorio),
            separacion,
            TextFormField(controller: _ciudad, decoration: const InputDecoration(labelText: 'Ciudad')),
            separacion,
            DropdownButtonFormField<int>(
              initialValue: _plan,
              decoration: const InputDecoration(labelText: 'Plan'),
              items: [
                for (final p in _planes ?? const <Map<String, dynamic>>[])
                  DropdownMenuItem(value: p['id'] as int, child: Text(etiqueta('${p['nombre']}'))),
              ],
              onChanged: (valor) => setState(() => _plan = valor),
            ),
            const SizedBox(height: 20),
            Text('Administrador de la empresa', style: Theme.of(context).textTheme.titleSmall),
            separacion,
            TextFormField(controller: _nombre, decoration: const InputDecoration(labelText: 'Nombre'), validator: _obligatorio),
            separacion,
            TextFormField(controller: _apellido, decoration: const InputDecoration(labelText: 'Apellido'), validator: _obligatorio),
            separacion,
            TextFormField(
              controller: _email,
              keyboardType: TextInputType.emailAddress,
              decoration: const InputDecoration(labelText: 'Correo'),
              validator: _correo,
            ),
            separacion,
            TextFormField(
              controller: _clave2,
              obscureText: true,
              decoration: const InputDecoration(labelText: 'Contraseña inicial'),
              validator: _clave,
            ),
            separacion,
            TextFormField(
              controller: _motivo,
              decoration: const InputDecoration(labelText: 'Motivo', hintText: 'Queda en el historial'),
              validator: _obligatorio,
            ),
            const SizedBox(height: 20),
            FilledButton(onPressed: _guardando ? null : _guardar, child: Text(_guardando ? 'Creando…' : 'Crear empresa')),
          ],
        ),
      ),
    );
  }
}

/// Miembros de una empresa: crear, corregir y cortar el acceso de una cuenta.
class EmpresaDetallePantalla extends StatefulWidget {
  const EmpresaDetallePantalla({super.key, required this.empresa});

  final Empresa empresa;

  @override
  State<EmpresaDetallePantalla> createState() => _EmpresaDetallePantallaState();
}

class _EmpresaDetallePantallaState extends State<EmpresaDetallePantalla> {
  final _lista = GlobalKey<VistaRemotaState<List<Map<String, dynamic>>>>();

  String get _ruta => '$_rutaTenants/${widget.empresa.id}/miembros';

  Future<void> _abrir(Map<String, dynamic>? miembro) async {
    final guardado = await Navigator.of(context).push<bool>(MaterialPageRoute(
      builder: (_) => MiembroPantalla(idEmpresa: widget.empresa.id, miembro: miembro),
    ));
    if (guardado == true) await _lista.currentState?.recargar();
  }

  Future<void> _alternar(Map<String, dynamic> miembro) async {
    final activar = miembro['activo'] != true;
    final motivo = await pedirTexto(context,
        titulo: '${activar ? 'Activar' : 'Desactivar'} a ${miembro['nombre']}', etiqueta: 'Motivo', accion: activar ? 'Activar' : 'Desactivar');
    if (motivo == null || !mounted) return;
    try {
      await SesionAlcance.leer(context).api.patch('$_ruta/${miembro['id']}/estado', {'activo': activar, 'motivo': motivo});
      await _lista.currentState?.recargar();
    } on ApiError catch (e) {
      if (mounted) mostrarError(context, e);
    }
  }

  @override
  Widget build(BuildContext context) {
    final empresa = widget.empresa;
    return Scaffold(
      appBar: AppBar(title: Text(empresa.razonSocial)),
      floatingActionButton: FloatingActionButton.extended(
        onPressed: () => _abrir(null),
        icon: const Icon(Icons.person_add_alt),
        label: const Text('Nuevo miembro'),
      ),
      body: VistaRemota<List<Map<String, dynamic>>>(
        key: _lista,
        cargar: (api) async => (await api.get(_ruta) as List).cast<Map<String, dynamic>>(),
        construir: (context, miembros) => ListView(
          padding: const EdgeInsets.fromLTRB(16, 8, 16, 96),
          children: [
            Text('Plan ${etiqueta(empresa.plan)} · ${etiqueta(empresa.estado)} · '
                '${empresa.vencimiento == null ? 'no vence' : 'vence ${formatoFecha(empresa.vencimiento)}'}'),
            const SizedBox(height: 8),
            for (final m in miembros)
              Card(
                child: ListTile(
                  title: Text('${m['nombre']} ${m['apellido']}'),
                  subtitle: Text('${m['email']}\n${(m['roles'] as List).map((r) => etiqueta('$r')).join(', ')}'),
                  isThreeLine: true,
                  onTap: () => _abrir(m),
                  trailing: PopupMenuButton<String>(
                    tooltip: 'Más acciones',
                    onSelected: (accion) => accion == 'editar' ? _abrir(m) : _alternar(m),
                    itemBuilder: (_) => [
                      const PopupMenuItem(value: 'editar', child: Text('Editar')),
                      PopupMenuItem(value: 'estado', child: Text(m['activo'] == true ? 'Desactivar cuenta' : 'Activar cuenta')),
                    ],
                  ),
                ),
              ),
          ],
        ),
      ),
    );
  }
}

/// Formulario de un miembro. Sin [miembro], crea una cuenta nueva.
class MiembroPantalla extends StatefulWidget {
  const MiembroPantalla({super.key, required this.idEmpresa, this.miembro});

  final int idEmpresa;
  final Map<String, dynamic>? miembro;

  @override
  State<MiembroPantalla> createState() => _MiembroPantallaState();
}

class _MiembroPantallaState extends State<MiembroPantalla> {
  final _formulario = GlobalKey<FormState>();
  late final _nombre = TextEditingController(text: widget.miembro?['nombre']?.toString() ?? '');
  late final _apellido = TextEditingController(text: widget.miembro?['apellido']?.toString() ?? '');
  late final _email = TextEditingController(text: widget.miembro?['email']?.toString() ?? '');
  final _claveNueva = TextEditingController();
  List<Map<String, dynamic>>? _roles;
  final _elegidos = <int>{};
  bool _guardando = false;

  bool get _editando => widget.miembro != null;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => _cargarRoles());
  }

  @override
  void dispose() {
    for (final c in [_nombre, _apellido, _email, _claveNueva]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _cargarRoles() async {
    try {
      final datos = await SesionAlcance.leer(context).api.get('$_rutaTenants/${widget.idEmpresa}/roles') as List;
      if (!mounted) return;
      final actuales = ((widget.miembro?['roles'] as List?) ?? const []).map((r) => '$r').toSet();
      setState(() {
        _roles = datos.cast<Map<String, dynamic>>();
        _elegidos.addAll(_roles!.where((r) => actuales.contains(r['nombre'])).map((r) => r['id'] as int));
      });
    } on ApiError catch (e) {
      if (mounted) mostrarError(context, e);
    }
  }

  Future<void> _guardar() async {
    if (!_formulario.currentState!.validate()) return;
    if (_elegidos.isEmpty) {
      avisar(context, 'Elige al menos un rol.', error: true);
      return;
    }
    final clave = _claveNueva.text.isEmpty ? null : _claveNueva.text;
    final cuerpo = {
      'nombre': _nombre.text.trim(),
      'apellido': _apellido.text.trim(),
      'email': _email.text.trim(),
      'password': clave,
      'passwordConfirmation': clave,
      'rolIds': _elegidos.toList(),
    };
    final ruta = '$_rutaTenants/${widget.idEmpresa}/miembros';
    setState(() => _guardando = true);
    try {
      final api = SesionAlcance.leer(context).api;
      if (_editando) {
        await api.put('$ruta/${widget.miembro!['id']}', cuerpo);
      } else {
        await api.post(ruta, cuerpo);
      }
      if (!mounted) return;
      avisar(context, _editando ? 'Cuenta actualizada.' : 'Miembro creado.');
      Navigator.of(context).pop(true);
    } on ApiError catch (e) {
      if (mounted) mostrarError(context, e);
    } finally {
      if (mounted) setState(() => _guardando = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    const separacion = SizedBox(height: 12);
    return Scaffold(
      appBar: AppBar(title: Text(_editando ? 'Editar a ${widget.miembro!['nombre']}' : 'Nuevo miembro')),
      body: Form(
        key: _formulario,
        child: ListView(
          padding: const EdgeInsets.all(16),
          children: [
            TextFormField(controller: _nombre, decoration: const InputDecoration(labelText: 'Nombre'), validator: _obligatorio),
            separacion,
            TextFormField(controller: _apellido, decoration: const InputDecoration(labelText: 'Apellido'), validator: _obligatorio),
            separacion,
            TextFormField(
              controller: _email,
              keyboardType: TextInputType.emailAddress,
              decoration: const InputDecoration(labelText: 'Correo'),
              validator: _correo,
            ),
            separacion,
            TextFormField(
              controller: _claveNueva,
              obscureText: true,
              decoration: InputDecoration(
                labelText: _editando ? 'Contraseña nueva' : 'Contraseña inicial',
                helperText: _editando ? 'Déjala vacía para no cambiarla.' : null,
              ),
              validator: (valor) => _editando && (valor == null || valor.isEmpty) ? null : _clave(valor),
            ),
            const SizedBox(height: 16),
            Text('Roles', style: Theme.of(context).textTheme.titleSmall),
            if (_roles == null) const Padding(padding: EdgeInsets.all(16), child: Center(child: CircularProgressIndicator())),
            for (final rol in _roles ?? const <Map<String, dynamic>>[])
              CheckboxListTile(
                contentPadding: EdgeInsets.zero,
                title: Text(etiqueta('${rol['nombre']}')),
                value: _elegidos.contains(rol['id']),
                onChanged: (marcado) => setState(() {
                  marcado == true ? _elegidos.add(rol['id'] as int) : _elegidos.remove(rol['id']);
                }),
              ),
            const SizedBox(height: 16),
            FilledButton(
              onPressed: _guardando ? null : _guardar,
              child: Text(_guardando ? 'Guardando…' : (_editando ? 'Guardar cambios' : 'Crear miembro')),
            ),
          ],
        ),
      ),
    );
  }
}
