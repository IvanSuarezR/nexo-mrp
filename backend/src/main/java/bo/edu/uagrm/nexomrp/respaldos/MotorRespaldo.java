package bo.edu.uagrm.nexomrp.respaldos;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.sql.ResultSetMetaData;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.respaldos.ModuloRespaldo.TablaRespaldo;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Exporta e importa los datos de una empresa tabla por tabla (JSON comprimido con gzip). La importación
 * usa SQL de PostgreSQL: conserva los identificadores originales (OVERRIDING SYSTEM VALUE) para que las
 * llaves foráneas sigan cuadrando, y debe correr dentro de la transacción de quien la llama.
 */
@Component
class MotorRespaldo {

    static final String FORMATO = "nexomrp-respaldo/1";
    private static final String TRIGGER_STOCK = "trg_movimiento_stock";

    private final JdbcTemplate jdbc;
    private final JsonMapper json;

    MotorRespaldo(JdbcTemplate jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    record Exportacion(byte[] contenido, int registros) {
    }

    Exportacion exportar(Long idEmpresa, List<ModuloRespaldo> modulos) {
        ObjectNode documento = json.createObjectNode();
        documento.put("formato", FORMATO);
        documento.put("idEmpresa", idEmpresa);
        documento.put("creadoEn", Instant.now().toString());
        ArrayNode listaModulos = documento.putArray("modulos");
        modulos.forEach(modulo -> listaModulos.add(modulo.name()));
        ObjectNode tablas = documento.putObject("tablas");
        int total = 0;
        for (ModuloRespaldo modulo : modulos) {
            for (TablaRespaldo tabla : modulo.getTablas()) {
                ObjectNode nodo = tablas.putObject(tabla.nombre());
                ArrayNode columnas = nodo.putArray("columnas");
                ArrayNode filas = nodo.putArray("filas");
                String pk = llavePrimaria(tabla.nombre());
                String llavePadre = tabla.esHija() ? llavePrimaria(tabla.tablaPadre()) : null;
                jdbc.query("SELECT * FROM " + tabla.nombre() + " WHERE " + tabla.filtro(llavePadre) + " ORDER BY " + pk,
                        rs -> {
                            ResultSetMetaData meta = rs.getMetaData();
                            if (columnas.isEmpty()) {
                                for (int i = 1; i <= meta.getColumnCount(); i++) {
                                    columnas.add(meta.getColumnName(i).toLowerCase());
                                }
                            }
                            ArrayNode fila = filas.addArray();
                            for (int i = 1; i <= meta.getColumnCount(); i++) {
                                int columna = i;
                                agregar(fila, rs.getObject(columna), meta.getColumnTypeName(columna).toLowerCase(),
                                        () -> rs.getString(columna));
                            }
                        }, idEmpresa);
                total += filas.size();
            }
        }
        return new Exportacion(comprimir(json.writeValueAsBytes(documento)), total);
    }

    /**
     * @param reemplazar {@code true}: borra los datos actuales de los módulos y los reemplaza por los del
     *                   respaldo; {@code false}: devuelve cada registro del respaldo a su estado guardado
     *                   (recrea los borrados y revierte cambios) y conserva lo creado después, salvo en las
     *                   tablas de estado, que quedan iguales al respaldo.
     * @return filas escritas por módulo.
     */
    Map<ModuloRespaldo, Integer> restaurar(Long idEmpresa, byte[] contenido, List<ModuloRespaldo> modulos, boolean reemplazar) {
        JsonNode documento = json.readTree(descomprimir(contenido));
        if (!FORMATO.equals(documento.path("formato").asString())) {
            throw new BadRequestException("El archivo no es un respaldo de NexoMRP.");
        }
        if (documento.path("idEmpresa").asLong() != idEmpresa) {
            throw new BadRequestException("El respaldo pertenece a otra empresa.");
        }
        JsonNode tablas = documento.path("tablas");
        validarPertenencia(idEmpresa, tablas, modulos);

        boolean conInventario = modulos.contains(ModuloRespaldo.INVENTARIO);
        boolean conTrigger = conInventario && existeTriggerStock();
        if (conTrigger) {
            // Los saldos se restauran tal cual: reinsertar movimientos no debe volver a aplicarlos.
            jdbc.execute("ALTER TABLE movimiento_inventario DISABLE TRIGGER " + TRIGGER_STOCK);
        }
        if (reemplazar) {
            List<ModuloRespaldo> inverso = new ArrayList<>(modulos);
            java.util.Collections.reverse(inverso);
            for (ModuloRespaldo modulo : inverso) {
                List<TablaRespaldo> tablasModulo = new ArrayList<>(modulo.getTablas());
                java.util.Collections.reverse(tablasModulo);
                for (TablaRespaldo tabla : tablasModulo) {
                    String llavePadre = tabla.esHija() ? llavePrimaria(tabla.tablaPadre()) : null;
                    jdbc.update("DELETE FROM " + tabla.nombre() + " WHERE " + tabla.filtro(llavePadre), idEmpresa);
                }
            }
        }
        Map<ModuloRespaldo, Integer> escritas = new LinkedHashMap<>();
        for (ModuloRespaldo modulo : modulos) {
            int filas = 0;
            for (TablaRespaldo tabla : modulo.getTablas()) {
                if (!reemplazar && tabla.esEstado()) {
                    jdbc.update("DELETE FROM " + tabla.nombre() + " WHERE " + tabla.filtro(null), idEmpresa);
                }
                filas += escribir(tabla.nombre(), tablas.path(tabla.nombre()), !reemplazar);
            }
            escritas.put(modulo, filas);
        }
        if (conTrigger) {
            jdbc.execute("ALTER TABLE movimiento_inventario ENABLE TRIGGER " + TRIGGER_STOCK);
        }
        return escritas;
    }

    /** Toda fila del respaldo debe ser de la empresa: id_empresa propio o un padre del mismo respaldo. */
    private void validarPertenencia(Long idEmpresa, JsonNode tablas, List<ModuloRespaldo> modulos) {
        Map<String, Set<String>> llavesPorTabla = new LinkedHashMap<>();
        for (ModuloRespaldo modulo : modulos) {
            for (TablaRespaldo tabla : modulo.getTablas()) {
                JsonNode nodo = tablas.path(tabla.nombre());
                List<String> columnas = columnas(nodo);
                String referencia = tabla.esHija() ? tabla.columnaPadre() : "id_empresa";
                int posicion = columnas.indexOf(referencia);
                int posicionPk = columnas.indexOf(llavePrimaria(tabla.nombre()));
                Set<String> llaves = new HashSet<>();
                Set<String> padres = tabla.esHija() ? llavesPorTabla.getOrDefault(tabla.tablaPadre(), Set.of()) : null;
                for (JsonNode fila : nodo.path("filas")) {
                    String valor = fila.get(posicion).asString();
                    boolean propia = tabla.esHija() ? padres.contains(valor) : String.valueOf(idEmpresa).equals(valor);
                    if (!propia) {
                        throw new BadRequestException("El respaldo contiene datos de otra empresa en " + tabla.nombre() + ".");
                    }
                    if (posicionPk >= 0) {
                        llaves.add(fila.get(posicionPk).asString());
                    }
                }
                llavesPorTabla.put(tabla.nombre(), llaves);
            }
        }
    }

    private int escribir(String tabla, JsonNode nodo, boolean combinar) {
        List<String> columnasRespaldo = columnas(nodo);
        if (columnasRespaldo.isEmpty() || nodo.path("filas").isEmpty()) {
            return 0;
        }
        Map<String, String> tiposActuales = tiposDeColumna(tabla);
        // Solo las columnas que siguen existiendo: un respaldo antiguo se puede restaurar tras una migración.
        List<Integer> posiciones = new ArrayList<>();
        List<String> columnas = new ArrayList<>();
        for (int i = 0; i < columnasRespaldo.size(); i++) {
            if (tiposActuales.containsKey(columnasRespaldo.get(i))) {
                posiciones.add(i);
                columnas.add(columnasRespaldo.get(i));
            }
        }
        String valores = columnas.stream()
                .map(c -> "bytea".equals(tiposActuales.get(c)) ? "decode(?, 'base64')" : "CAST(? AS " + tiposActuales.get(c) + ")")
                .collect(Collectors.joining(", "));
        StringBuilder sql = new StringBuilder("INSERT INTO ").append(tabla).append(" (")
                .append(String.join(", ", columnas)).append(") OVERRIDING SYSTEM VALUE VALUES (").append(valores).append(")");
        if (combinar) {
            String pk = llavePrimaria(tabla);
            String actualizar = columnas.stream().filter(c -> !c.equals(pk))
                    .map(c -> c + " = EXCLUDED." + c).collect(Collectors.joining(", "));
            sql.append(" ON CONFLICT (").append(pk).append(") DO ")
                    .append(actualizar.isEmpty() ? "NOTHING" : "UPDATE SET " + actualizar);
        }
        List<Object[]> lote = new ArrayList<>();
        for (JsonNode fila : nodo.path("filas")) {
            Object[] parametros = new Object[posiciones.size()];
            for (int i = 0; i < posiciones.size(); i++) {
                JsonNode valor = fila.get(posiciones.get(i));
                parametros[i] = valor == null || valor.isNull() ? null : valor.asString();
            }
            lote.add(parametros);
        }
        if (combinar) {
            quitarRecreados(tabla, columnas, tiposActuales, lote);
        }
        jdbc.batchUpdate(sql.toString(), lote);
        return lote.size();
    }

    /**
     * Un registro borrado y vuelto a crear tiene otra llave primaria pero el mismo valor único (el mismo día
     * del calendario, el mismo código): se quita para que el del respaldo pueda volver. Si otros datos
     * dependen de él, la base lo impide y la restauración se cancela entera.
     */
    private void quitarRecreados(String tabla, List<String> columnas, Map<String, String> tipos, List<Object[]> lote) {
        String pk = llavePrimaria(tabla);
        int posicionPk = columnas.indexOf(pk);
        Map<String, List<String>> unicas = new LinkedHashMap<>();
        jdbc.query("SELECT tc.constraint_name, kcu.column_name FROM information_schema.table_constraints tc "
                        + "JOIN information_schema.key_column_usage kcu ON tc.constraint_name = kcu.constraint_name "
                        + "AND tc.table_schema = kcu.table_schema AND tc.table_name = kcu.table_name "
                        + "WHERE tc.constraint_type = 'UNIQUE' AND tc.table_schema = current_schema() AND tc.table_name = ? "
                        + "ORDER BY tc.constraint_name, kcu.ordinal_position",
                rs -> {
                    unicas.computeIfAbsent(rs.getString(1), n -> new ArrayList<>()).add(rs.getString(2));
                }, tabla);
        for (List<String> unica : unicas.values()) {
            if (posicionPk < 0 || !columnas.containsAll(unica)) {
                continue;
            }
            String condicion = unica.stream().map(c -> c + " = CAST(? AS " + tipos.get(c) + ")")
                    .collect(Collectors.joining(" AND "));
            List<Object[]> parametros = lote.stream().map(fila -> {
                Object[] valores = new Object[unica.size() + 1];
                for (int i = 0; i < unica.size(); i++) {
                    valores[i] = fila[columnas.indexOf(unica.get(i))];
                }
                valores[unica.size()] = fila[posicionPk];
                return valores;
            }).toList();
            jdbc.batchUpdate("DELETE FROM " + tabla + " WHERE " + condicion + " AND " + pk + " <> CAST(? AS "
                    + tipos.get(pk) + ")", parametros);
        }
    }

    private List<String> columnas(JsonNode nodo) {
        List<String> columnas = new ArrayList<>();
        nodo.path("columnas").forEach(c -> columnas.add(c.asString()));
        return columnas;
    }

    private Map<String, String> tiposDeColumna(String tabla) {
        Map<String, String> tipos = new LinkedHashMap<>();
        jdbc.query("SELECT column_name, udt_name FROM information_schema.columns "
                        + "WHERE table_schema = current_schema() AND table_name = ?",
                rs -> {
                    tipos.put(rs.getString(1), rs.getString(2));
                }, tabla);
        return tipos;
    }

    private String llavePrimaria(String tabla) {
        // Consulta estándar de information_schema: sirve en PostgreSQL y en el H2 de las pruebas.
        List<String> columnas = jdbc.queryForList(
                "SELECT DISTINCT LOWER(kcu.column_name) FROM information_schema.table_constraints tc "
                        + "JOIN information_schema.key_column_usage kcu ON tc.constraint_name = kcu.constraint_name "
                        + "AND tc.table_schema = kcu.table_schema AND tc.table_name = kcu.table_name "
                        + "WHERE tc.constraint_type = 'PRIMARY KEY' AND LOWER(tc.table_name) = ?",
                String.class, tabla);
        if (columnas.size() != 1) {
            throw new IllegalStateException("La tabla " + tabla + " no tiene una llave primaria simple");
        }
        return columnas.getFirst().toLowerCase();
    }

    private boolean existeTriggerStock() {
        Integer cantidad = jdbc.queryForObject(
                "SELECT COUNT(*) FROM pg_trigger WHERE tgname = ? AND NOT tgisinternal", Integer.class, TRIGGER_STOCK);
        return cantidad != null && cantidad > 0;
    }

    @FunctionalInterface
    private interface ComoTexto {
        String leer() throws java.sql.SQLException;
    }

    private static void agregar(ArrayNode fila, Object valor, String tipo, ComoTexto comoTexto) throws java.sql.SQLException {
        if (valor == null) {
            fila.addNull();
        } else if (valor instanceof byte[] bytes) {
            fila.add(Base64.getEncoder().encodeToString(bytes));
        } else if (valor instanceof Timestamp ts) {
            fila.add(tipo.contains("tz") || tipo.contains("time zone") ? ts.toInstant().toString()
                    : ts.toLocalDateTime().toString());
        } else if (valor instanceof OffsetDateTime fecha) {
            fila.add(fecha.toInstant().toString());
        } else if (valor instanceof java.sql.Date fecha) {
            fila.add(fecha.toLocalDate().toString());
        } else if (valor instanceof BigDecimal numero) {
            fila.add(numero.toPlainString());
        } else if (valor instanceof Number || valor instanceof Boolean || valor instanceof String) {
            fila.add(String.valueOf(valor));
        } else {
            // jsonb, uuid u otros tipos del driver: su representación de texto es la que acepta CAST.
            fila.add(comoTexto.leer());
        }
    }

    private static byte[] comprimir(byte[] datos) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(salida)) {
            gzip.write(datos);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return salida.toByteArray();
    }

    private static byte[] descomprimir(byte[] datos) {
        try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(datos))) {
            return gzip.readAllBytes();
        } catch (IOException e) {
            throw new BadRequestException("El archivo del respaldo está dañado.");
        }
    }
}
