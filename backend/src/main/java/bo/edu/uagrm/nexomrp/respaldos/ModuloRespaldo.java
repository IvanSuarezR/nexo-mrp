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

    CATALOGO("Catálogo de artículos", List.of(
            TablaRespaldo.deEmpresa("articulo"),
            TablaRespaldo.deEmpresa("parametro_planificacion"))),

    BOM("Listas de materiales", List.of(
            TablaRespaldo.deEmpresa("bom"),
            TablaRespaldo.deEmpresa("bom_detalle"))),

    INVENTARIO("Almacenes e inventario", List.of(
            TablaRespaldo.deEmpresa("almacen"),
            TablaRespaldo.deEmpresa("ubicacion"),
            TablaRespaldo.deEmpresa("stock"),
            TablaRespaldo.deEmpresa("lote"),
            TablaRespaldo.deEmpresa("stock_lote"),
            TablaRespaldo.deEmpresa("movimiento_inventario"),
            TablaRespaldo.deEmpresa("registro_regularizacion_lote"))),

    DEMANDA("Pedidos de clientes", List.of(
            TablaRespaldo.deEmpresa("pedido_cliente"),
            TablaRespaldo.hija("pedido_cliente_detalle", "id_pedido", "pedido_cliente"))),

    PRODUCCION("Plan maestro de producción", List.of(
            TablaRespaldo.deEmpresa("plan_maestro_produccion"))),

    COMPRAS("Proveedores", List.of(
            TablaRespaldo.deEmpresa("proveedor"),
            TablaRespaldo.hija("articulo_proveedor", "id_proveedor", "proveedor"))),

    CONFIGURACION("Configuración y personalización", List.of(
            TablaRespaldo.deEmpresa("parametro_sistema"),
            TablaRespaldo.deEmpresa("calendario_fabrica"),
            TablaRespaldo.deEmpresa("tenant_ui_config"),
            TablaRespaldo.deEmpresa("qbe_consulta_guardada"))),

    MRP("Corridas y resultados MRP", List.of(
            TablaRespaldo.deEmpresa("mrp_corrida"),
            TablaRespaldo.hija("mrp_matriz_periodo", "id_corrida", "mrp_corrida"),
            TablaRespaldo.deEmpresa("orden_planificada_mrp"),
            TablaRespaldo.deEmpresa("mensaje_excepcion_mrp"),
            TablaRespaldo.hija("mrp_pegging", "id_orden_planificada", "orden_planificada_mrp")));

    private final String nombre;
    private final List<TablaRespaldo> tablas;

    ModuloRespaldo(String nombre, List<TablaRespaldo> tablas) {
        this.nombre = nombre;
        this.tablas = tablas;
    }

    public String getNombre() {
        return nombre;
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
     */
    public record TablaRespaldo(String nombre, String columnaPadre, String tablaPadre) {

        static TablaRespaldo deEmpresa(String nombre) {
            return new TablaRespaldo(nombre, null, null);
        }

        static TablaRespaldo hija(String nombre, String columnaPadre, String tablaPadre) {
            return new TablaRespaldo(nombre, columnaPadre, tablaPadre);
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
