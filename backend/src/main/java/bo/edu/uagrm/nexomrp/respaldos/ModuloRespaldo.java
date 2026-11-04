package bo.edu.uagrm.nexomrp.respaldos;

import java.util.List;

/**
 * Datos de una empresa agrupados para respaldar y restaurar. El orden de los módulos y de sus tablas
 * respeta las llaves foráneas: se insertan de arriba abajo y se borran al revés.
 *
 * <p>No se respaldan usuarios ni roles (una restauración no debe dejar a nadie sin acceso), ni la
 * bitácora (es inmutable), ni suscripciones y pagos (los administra la plataforma), ni las unidades de
 * medida (son un catálogo global compartido por todas las empresas).
 */
public enum ModuloRespaldo {

    CATALOGO("Catálogo de artículos", "Artículos y sus parámetros de planificación.", List.of(
            TablaRespaldo.deEmpresa("articulo"),
            TablaRespaldo.deEmpresa("parametro_planificacion"))),

    BOM("Listas de materiales", "Listas de materiales y sus componentes.", List.of(
            TablaRespaldo.deEmpresa("bom"),
            TablaRespaldo.deEmpresa("bom_detalle"))),

    INVENTARIO("Almacenes e inventario", "Almacenes, ubicaciones, saldos y movimientos.", List.of(
            TablaRespaldo.deEmpresa("almacen"),
            TablaRespaldo.deEmpresa("ubicacion"),
            TablaRespaldo.deEmpresa("stock"),
            TablaRespaldo.deEmpresa("movimiento_inventario"))),

    DEMANDA("Pedidos de clientes", "Pedidos de clientes y sus líneas.", List.of(
            TablaRespaldo.deEmpresa("pedido_cliente"),
            TablaRespaldo.hija("pedido_cliente_detalle", "id_pedido", "pedido_cliente"))),

    PRODUCCION("Plan maestro de producción", "Semanas planificadas del plan maestro.", List.of(
            TablaRespaldo.deEmpresa("plan_maestro_produccion"))),

    COMPRAS("Proveedores", "Proveedores y los artículos que suministran.", List.of(
            TablaRespaldo.deEmpresa("proveedor"),
            TablaRespaldo.hija("articulo_proveedor", "id_proveedor", "proveedor"))),

    CONFIGURACION("Configuración y personalización",
            "Parámetros, calendario, colores, logo y menú de la empresa, y consultas guardadas. "
                    + "No incluye la apariencia personal de cada usuario.",
            List.of(
                    TablaRespaldo.estado("parametro_sistema"),
                    TablaRespaldo.estado("calendario_fabrica"),
                    TablaRespaldo.estado("tenant_ui_config"),
                    TablaRespaldo.deEmpresa("qbe_consulta_guardada"))),

    MRP("Corridas y resultados MRP", "Corridas, matriz, órdenes planificadas, mensajes y pegging.", List.of(
            TablaRespaldo.deEmpresa("mrp_corrida"),
            TablaRespaldo.hija("mrp_matriz_periodo", "id_corrida", "mrp_corrida"),
            TablaRespaldo.deEmpresa("orden_planificada_mrp"),
            TablaRespaldo.deEmpresa("mensaje_excepcion_mrp"),
            TablaRespaldo.hija("mrp_pegging", "id_orden_planificada", "orden_planificada_mrp")));

    private final String nombre;
    private final String descripcion;
    private final List<TablaRespaldo> tablas;

    ModuloRespaldo(String nombre, String descripcion, List<TablaRespaldo> tablas) {
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.tablas = tablas;
    }

    public String getNombre() {
        return nombre;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public List<TablaRespaldo> getTablas() {
        return tablas;
    }

    /**
     * Tabla respaldada. Las tablas hijas no tienen id_empresa: se filtran por su padre.
     *
     * @param nombre       nombre de la tabla.
     * @param columnaPadre columna que apunta al padre; {@code null} si la tabla tiene id_empresa.
     * @param tablaPadre   tabla padre (con id_empresa).
     * @param esEstado     guarda cómo está configurada la empresa, no registros que se acumulan: restaurarla
     *                     siempre la deja igual al respaldo, también por módulos. Sin esto, una empresa que
     *                     respaldó con la apariencia por defecto (sin fila) no podría volver a ella.
     */
    public record TablaRespaldo(String nombre, String columnaPadre, String tablaPadre, boolean esEstado) {

        static TablaRespaldo deEmpresa(String nombre) {
            return new TablaRespaldo(nombre, null, null, false);
        }

        static TablaRespaldo estado(String nombre) {
            return new TablaRespaldo(nombre, null, null, true);
        }

        static TablaRespaldo hija(String nombre, String columnaPadre, String tablaPadre) {
            return new TablaRespaldo(nombre, columnaPadre, tablaPadre, false);
        }

        boolean esHija() {
            return columnaPadre != null;
        }

        /** Condición SQL que limita la tabla a una empresa (un único parámetro: id_empresa). */
        String filtro(String llavePadre) {
            return esHija()
                    ? columnaPadre + " IN (SELECT " + llavePadre + " FROM " + tablaPadre + " WHERE id_empresa = ?)"
                    : "id_empresa = ?";
        }
    }
}
