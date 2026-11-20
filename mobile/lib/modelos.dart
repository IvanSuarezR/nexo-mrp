/// Modelos de las respuestas de la API que usa la app.
library;

double _numero(dynamic valor) => valor is num ? valor.toDouble() : double.tryParse('${valor ?? ''}') ?? 0;

DateTime? _fecha(dynamic valor) => valor == null ? null : DateTime.tryParse(valor.toString())?.toLocal();

class Articulo {
  Articulo.desdeJson(Map<String, dynamic> json)
      : id = json['id'] as int,
        codigo = (json['codigo'] ?? '').toString(),
        descripcion = (json['descripcion'] ?? '').toString(),
        tipo = json['tipo']?.toString(),
        origen = json['origen']?.toString(),
        unidad = (json['simboloUnidad'] ?? json['nombreUnidad'] ?? '').toString(),
        leadTime = (json['leadTime'] as num?)?.toInt(),
        claseAbc = json['clasificacionAbc']?.toString(),
        activo = json['activo'] != false;

  final int id;
  final String codigo;
  final String descripcion;
  final String? tipo;
  final String? origen;
  final String unidad;
  final int? leadTime;
  final String? claseAbc;
  final bool activo;

  bool coincide(String texto) {
    final t = texto.trim().toLowerCase();
    return t.isEmpty || codigo.toLowerCase().contains(t) || descripcion.toLowerCase().contains(t);
  }
}

class UnidadMedida {
  UnidadMedida.desdeJson(Map<String, dynamic> json)
      : id = json['id'] as int,
        nombre = (json['nombre'] ?? '').toString(),
        simbolo = (json['simbolo'] ?? '').toString();

  final int id;
  final String nombre;
  final String simbolo;
}

class Saldo {
  Saldo.desdeJson(Map<String, dynamic> json)
      : idArticulo = json['idArticulo'] as int,
        codigoArticulo = (json['codigoArticulo'] ?? '').toString(),
        descripcionArticulo = (json['descripcionArticulo'] ?? '').toString(),
        unidad = (json['unidadMedida'] ?? '').toString(),
        idAlmacen = json['idAlmacen'] as int,
        almacen = (json['nombreAlmacen'] ?? '').toString(),
        cantidad = _numero(json['cantidadDisponible']);

  final int idArticulo;
  final String codigoArticulo;
  final String descripcionArticulo;
  final String unidad;
  final int idAlmacen;
  final String almacen;
  final double cantidad;
}

class Almacen {
  Almacen.desdeJson(Map<String, dynamic> json)
      : id = json['id'] as int,
        nombre = (json['nombre'] ?? '').toString(),
        activo = json['activo'] != false;

  final int id;
  final String nombre;
  final bool activo;
}

class Ubicacion {
  Ubicacion.desdeJson(Map<String, dynamic> json)
      : id = json['id'] as int,
        nombre = (json['nombre'] ?? '').toString();

  final int id;
  final String nombre;
}

class LineaPedido {
  LineaPedido.desdeJson(Map<String, dynamic> json)
      : codigoArticulo = (json['codigoArticulo'] ?? '').toString(),
        descripcionArticulo = (json['descripcionArticulo'] ?? '').toString(),
        unidad = (json['unidadMedida'] ?? '').toString(),
        cantidad = _numero(json['cantidad']);

  final String codigoArticulo;
  final String descripcionArticulo;
  final String unidad;
  final double cantidad;
}

class Pedido {
  Pedido.desdeJson(Map<String, dynamic> json)
      : id = json['id'] as int,
        codigo = (json['codigoPedido'] ?? '').toString(),
        cliente = (json['cliente'] ?? '').toString(),
        fechaEmision = _fecha(json['fechaEmision']),
        fechaComprometida = _fecha(json['fechaComprometida']),
        estado = (json['estado'] ?? '').toString(),
        lineas = ((json['lineas'] as List?) ?? const [])
            .map((l) => LineaPedido.desdeJson(l as Map<String, dynamic>))
            .toList();

  final int id;
  final String codigo;
  final String cliente;
  final DateTime? fechaEmision;
  final DateTime? fechaComprometida;
  final String estado;
  final List<LineaPedido> lineas;
}

class CorridaMrp {
  CorridaMrp.desdeJson(Map<String, dynamic> json)
      : id = json['id'] as int,
        codigo = (json['codigo'] ?? '#${json['id']}').toString(),
        fecha = _fecha(json['fechaEjecucion']),
        tipo = (json['tipo'] ?? '').toString(),
        estado = (json['estado'] ?? '').toString(),
        articulos = (json['totalArticulosProcesados'] as num?)?.toInt() ?? 0,
        ordenes = (json['totalOrdenesGeneradas'] as num?)?.toInt() ?? 0;

  final int id;
  final String codigo;
  final DateTime? fecha;
  final String tipo;
  final String estado;
  final int articulos;
  final int ordenes;
}

class OrdenPlanificada {
  OrdenPlanificada.desdeJson(Map<String, dynamic> json)
      : id = json['id'] as int,
        estado = (json['estado'] ?? 'PLANIFICADA').toString(),
        codigoArticulo = (json['articuloCodigo'] ?? '').toString(),
        descripcionArticulo = (json['articuloDescripcion'] ?? '').toString(),
        tipo = (json['tipoOrden'] ?? '').toString(),
        cantidad = _numero(json['cantidad']),
        fechaLiberacion = _fecha(json['fechaLiberacion']),
        fechaRequerida = _fecha(json['fechaRequerida']),
        semana = (json['semanaPeriodo'] as num?)?.toInt();

  final int id;

  /// PLANIFICADA, LIBERADA o CANCELADA.
  final String estado;
  final String codigoArticulo;
  final String descripcionArticulo;
  final String tipo;
  final double cantidad;
  final DateTime? fechaLiberacion;
  final DateTime? fechaRequerida;
  final int? semana;
}

class ExcepcionMrp {
  ExcepcionMrp.desdeJson(Map<String, dynamic> json)
      : codigoArticulo = (json['articuloCodigo'] ?? '').toString(),
        tipo = (json['tipoExcepcion'] ?? '').toString(),
        descripcion = (json['descripcion'] ?? '').toString(),
        resuelto = json['resuelto'] == true;

  final String codigoArticulo;
  final String tipo;
  final String descripcion;
  final bool resuelto;
}

class Notificacion {
  Notificacion.desdeJson(Map<String, dynamic> json)
      : id = json['id'] as int,
        tipo = (json['tipo'] ?? '').toString(),
        severidad = (json['severidad'] ?? '').toString(),
        titulo = (json['titulo'] ?? '').toString(),
        detalle = (json['detalle'] ?? '').toString(),
        codigoArticulo = json['articuloCodigo']?.toString(),
        leida = json['leida'] == true,
        creada = _fecha(json['creadaEn']);

  final int id;
  final String tipo;
  final String severidad;
  final String titulo;
  final String detalle;
  final String? codigoArticulo;
  final bool leida;
  final DateTime? creada;
}

class Empresa {
  Empresa.desdeJson(Map<String, dynamic> json)
      : id = json['idEmpresa'] as int,
        razonSocial = (json['razonSocial'] ?? '').toString(),
        nit = (json['nit'] ?? '').toString(),
        plan = (json['planActual'] ?? '').toString(),
        estado = (json['estadoSuscripcion'] ?? '').toString(),
        vencimiento = _fecha(json['fechaVencimiento']),
        usuarios = (json['totalUsuarios'] as num?)?.toInt() ?? 0,
        articulos = (json['totalArticulos'] as num?)?.toInt() ?? 0,
        adminEmail = json['adminEmail']?.toString(),
        planSolicitado = (json['solicitudUpgradePendiente'] as Map<String, dynamic>?)?['planSolicitadoNombre']?.toString();

  final int id;
  final String razonSocial;
  final String nit;
  final String plan;
  final String estado;
  final DateTime? vencimiento;
  final int usuarios;
  final int articulos;
  final String? adminEmail;

  /// Plan pedido en una solicitud de cambio pagada por QR o transferencia, si hay una pendiente.
  final String? planSolicitado;

  /// Hay un pago por verificar: el alta de la empresa o un cambio de plan.
  bool get pagoPorVerificar => estado == 'PENDIENTE_VERIFICACION' || planSolicitado != null;

  /// Espera algo del Super Admin: un pago por verificar o una suscripción que no está activa.
  bool get porAtender => pagoPorVerificar || estado != 'ACTIVA';
}

/// Línea de una orden de compra aprobada que falta recibir.
class LineaOrdenCompra {
  LineaOrdenCompra.desdeJson(Map<String, dynamic> json)
      : id = json['id'] as int,
        articuloId = json['articuloId'] as int,
        codigo = (json['articuloCodigo'] ?? '').toString(),
        descripcion = (json['articuloDescripcion'] ?? '').toString(),
        unidad = (json['unidad'] ?? '').toString(),
        cantidad = _numero(json['cantidad']),
        recibida = _numero(json['cantidadRecibida']),
        pendiente = _numero(json['cantidadPendiente']),
        fechaRequerida = _fecha(json['fechaRequerida']),
        controlaLote = json['controlaLote'] == true;

  final int id;
  final int articuloId;
  final String codigo;
  final String descripcion;
  final String unidad;
  final double cantidad;
  final double recibida;
  final double pendiente;

  /// Para cuándo lo necesita el MRP: una orden que sale del MRP lleva una línea por semana del mismo artículo.
  final DateTime? fechaRequerida;
  final bool controlaLote;
}

/// Orden de compra aprobada o recibida en parte: lo que el almacén espera.
class OrdenCompra {
  OrdenCompra.desdeJson(Map<String, dynamic> json)
      : id = json['id'] as int,
        codigo = (json['codigo'] ?? '').toString(),
        proveedor = (json['proveedor'] ?? '').toString(),
        estado = (json['estado'] ?? '').toString(),
        fechaEntrega = _fecha(json['fechaEntrega']),
        atrasada = json['atrasada'] == true,
        lineas = ((json['lineas'] as List?) ?? const [])
            .map((l) => LineaOrdenCompra.desdeJson(l as Map<String, dynamic>))
            .toList();

  final int id;
  final String codigo;
  final String proveedor;
  final String estado;
  final DateTime? fechaEntrega;
  final bool atrasada;
  final List<LineaOrdenCompra> lineas;

  List<LineaOrdenCompra> get pendientes => lineas.where((l) => l.pendiente > 0).toList();

  /// La línea del artículo escaneado, por código (sin distinguir mayúsculas ni espacios). Si el artículo va en
  /// varias líneas (una por semana), la que se necesita antes y que todavía no se anotó ([anotadas]).
  LineaOrdenCompra? lineaDe(String codigo, {Set<int> anotadas = const {}}) {
    final buscado = codigo.trim().toUpperCase();
    final candidatas = pendientes.where((l) => l.codigo.toUpperCase() == buscado).toList()
      ..sort((a, b) => (a.fechaRequerida ?? DateTime(9999)).compareTo(b.fechaRequerida ?? DateTime(9999)));
    if (candidatas.isEmpty) return null;
    return candidatas.firstWhere((l) => !anotadas.contains(l.id), orElse: () => candidatas.first);
  }

  /// El artículo va en más de una línea: hay que mostrar para qué fecha es cada una.
  bool repetido(LineaOrdenCompra linea) => lineas.where((l) => l.codigo == linea.codigo).length > 1;
}
