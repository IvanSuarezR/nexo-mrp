package bo.edu.uagrm.nexomrp.reports;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeConsultaRequest;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeEntidadMetadato;
import bo.edu.uagrm.nexomrp.reports.ReportDtos.QbeFiltro;
import tools.jackson.databind.json.JsonMapper;

class QbeTraductorIaTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final List<QbeEntidadMetadato> ENTIDADES = new QbeReportService(null, null).getMetadatos();
    private static final LocalDate HOY = LocalDate.of(2026, 10, 30);

    private static QbeTraductorIa traductorQueResponde(String respuesta) {
        return new QbeTraductorIa(JSON, (instruccion, frase) -> respuesta);
    }

    private static QbeConsultaRequest traducir(QbeTraductorIa traductor) {
        return traductor.traducir("lo que sea", ENTIDADES, List.of("Almacén Central"), HOY).orElse(null);
    }

    @Test
    void sinProveedorConfiguradoNoTraduceNada() {
        QbeTraductorIa traductor = new QbeTraductorIa(JSON, "", "", "openai/gpt-oss-120b");
        assertFalse(traductor.habilitado());
        assertTrue(traductor.traducir("artículos clase A", ENTIDADES, List.of(), HOY).isEmpty());
    }

    @Test
    void validaLaRespuesta() {
        QbeConsultaRequest consulta = traducir(traductorQueResponde("""
                Aquí está:
                ```json
                {"entidad": "articulos", "filtros": [
                  {"campo": "clasificacionAbc", "operador": "IGUAL", "valor": "a"},
                  {"campo": "origen", "operador": "IGUAL", "valor": "fabricado"},
                  {"campo": "leadTime", "operador": "MAYOR_QUE", "valor": 3}
                ], "ordenCampo": "leadTime", "ordenDireccion": "desc"}
                ```"""));

        assertEquals("ARTICULOS", consulta.entidad());
        assertEquals(List.of(
                new QbeFiltro("clasificacionAbc", "IGUAL", "A", null),
                new QbeFiltro("origen", "IGUAL", "FABRICADO", null),
                new QbeFiltro("leadTime", "MAYOR_QUE", "3", null)), consulta.filtros());
        assertEquals("leadTime", consulta.ordenCampo());
        assertEquals("DESC", consulta.ordenDireccion());
    }

    @Test
    void elTextoQueContieneVaEnSingularParaEncontrarElArticulo() {
        QbeConsultaRequest consulta = traducir(traductorQueResponde(
                "{\"entidad\": \"LINEAS_PEDIDO\", \"filtros\": [{\"campo\": \"descripcionArticulo\", \"operador\": \"CONTIENE\", \"valor\": \"mesas\"}]}"));
        assertEquals("mesa", consulta.filtros().get(0).valor());
        assertEquals("tornillo de madera", QbeTraductorIa.singular("tornillos de madera"));
        assertEquals("barniz", QbeTraductorIa.singular("barniz"));
        assertEquals("pino", QbeTraductorIa.singular("pino"));
    }

    @Test
    void aceptaAgrupacionesValidasYDescartaLasMalArmadasSinPerderLaConsulta() {
        String base = "{\"entidad\": \"INVENTARIO_STOCK\", \"filtros\": [], ";
        QbeConsultaRequest suma = traducir(traductorQueResponde(base
                + "\"agruparPor\": \"nombreAlmacen\", \"agregacion\": \"sum\", \"metrica\": \"cantidadDisponible\"}"));
        assertEquals(new ReportDtos.QbeAgrupacion("nombreAlmacen", "SUMA", "cantidadDisponible"), suma.agrupacion());

        // Sumar un texto no tiene sentido: queda el conteo por almacén.
        QbeConsultaRequest conteo = traducir(traductorQueResponde(base
                + "\"agruparPor\": \"nombreAlmacen\", \"agregacion\": \"SUMA\", \"metrica\": \"descripcionArticulo\"}"));
        assertEquals(new ReportDtos.QbeAgrupacion("nombreAlmacen", "CONTEO", null), conteo.agrupacion());

        // Agrupar por una cantidad o por un campo que no existe se ignora, pero la consulta sigue.
        for (String campo : List.of("cantidadDisponible", "inventado")) {
            QbeConsultaRequest sinAgrupar = traducir(traductorQueResponde(base + "\"agruparPor\": \"" + campo + "\"}"));
            assertEquals("INVENTARIO_STOCK", sinAgrupar.entidad());
            assertEquals(null, sinAgrupar.agrupacion(), campo);
        }
    }

    @Test
    void unFiltroNoValidoInvalidaLaConsultaEnVezDeAmpliarElReporte() {
        for (String filtro : List.of(
                "{\"campo\": \"inventado\", \"operador\": \"IGUAL\", \"valor\": \"x\"}",
                "{\"campo\": \"leadTime\", \"operador\": \"CONTIENE\", \"valor\": \"3\"}",
                "{\"campo\": \"tipo\", \"operador\": \"IGUAL\", \"valor\": \"SUMINISTRO\"}",
                "{\"campo\": \"tipo\", \"operador\": \"CONTIENE\", \"valor\": \"SUMINISTRO\"}",
                "{\"campo\": \"descripcion\", \"operador\": \"MAYOR_QUE\", \"valor\": \"mesa\"}",
                "{\"campo\": \"codigo\", \"operador\": \"DROP TABLE\", \"valor\": \"1\"}")) {
            assertEquals(null, traducir(traductorQueResponde(
                    "{\"entidad\": \"ARTICULOS\", \"filtros\": [{\"campo\": \"origen\", \"operador\": \"IGUAL\", \"valor\": \"FABRICADO\"}, "
                            + filtro + "]}")), filtro);
        }
    }

    @Test
    void entiendeLosOperadoresMalEscritosYLasOpcionesParciales() {
        QbeConsultaRequest consulta = traducir(traductorQueResponde("""
                {"entidad": "ARTICULOS", "filtros": [
                  {"campo": "descripcion", "operador": "CONTENIE", "valor": "pino"},
                  {"campo": "leadTime", "operador": ">", "valor": 3},
                  {"campo": "tipo", "operador": "CONTIENE", "valor": "materia"}
                ]}"""));

        assertEquals(List.of(
                new QbeFiltro("descripcion", "CONTIENE", "pino", null),
                new QbeFiltro("leadTime", "MAYOR_QUE", "3", null),
                new QbeFiltro("tipo", "CONTIENE", "MATERIA", null)), consulta.filtros());
    }

    @Test
    void aceptaRangosDeFechasYValoresDeOpcionConEspacios() {
        QbeConsultaRequest consulta = traducir(traductorQueResponde("""
                {"entidad": "PEDIDOS_CLIENTE", "filtros": [
                  {"campo": "fechaComprometida", "operador": "ENTRE", "valor": "2026-11-01", "valorHasta": "2026-11-30"},
                  {"campo": "estado", "operador": "IGUAL", "valor": "en produccion"}
                ]}"""));

        assertEquals(List.of(
                new QbeFiltro("fechaComprometida", "ENTRE", "2026-11-01", "2026-11-30"),
                new QbeFiltro("estado", "IGUAL", "EN_PRODUCCION", null)), consulta.filtros());
    }

    @Test
    void respetaCuantasFilasPideYElTituloDelReporte() {
        QbeTraductorIa.Interpretacion lo = traductorQueResponde("""
                {"titulo": "Artículos que más tardan", "entidad": "ARTICULOS", "filtros": [],
                 "ordenCampo": "leadTime", "ordenDireccion": "DESC", "limite": 5}""")
                .interpretar("los 5 que más tardan", ENTIDADES, List.of(), HOY, false).orElseThrow();
        assertEquals("Artículos que más tardan", lo.titulo());
        assertEquals(5, lo.consulta().tamano());
        assertEquals("DESC", lo.consulta().ordenDireccion());
        assertEquals(25, traducir(traductorQueResponde("{\"entidad\": \"ARTICULOS\", \"limite\": 90000}")).tamano());
        assertEquals("Entradas del 19/11/2026", traductorQueResponde(
                "{\"titulo\": \"entradas del 2026-11-19\", \"entidad\": \"MOVIMIENTOS_INVENTARIO\", \"filtros\": []}")
                .interpretar("qué entró ayer", ENTIDADES, List.of(), HOY, false).orElseThrow().titulo());
    }

    @Test
    void unaFraseQueNoTieneQueVerConLaFabricaNoSeConvierteEnConsulta() {
        assertEquals(QbeTraductorIa.NO_ENTENDIDO, traductorQueResponde("{\"error\": \"no entendido\"}")
                .interpretar("capital de Francia", ENTIDADES, List.of(), HOY, true).orElseThrow().indicador());
    }

    @Test
    void elAsistenteAceptaIndicadoresYConsultasNo() {
        QbeTraductorIa traductor = traductorQueResponde("{\"indicador\": \"valor_inventario\"}");
        assertEquals("VALOR_INVENTARIO", traductor.interpretar("cuánta plata hay", ENTIDADES, List.of(), HOY, true)
                .orElseThrow().indicador());
        assertTrue(traductor.interpretar("cuánta plata hay", ENTIDADES, List.of(), HOY, false).isEmpty());
        assertTrue(traductorQueResponde("{\"indicador\": \"BORRAR_TODO\"}")
                .interpretar("x", ENTIDADES, List.of(), HOY, true).isEmpty());
    }

    @Test
    void siNoEntiendeOSiLaEntidadNoExisteRespondeElInterpreteLocal() {
        assertEquals(null, traducir(traductorQueResponde("{\"error\": \"no entendido\"}")));
        assertEquals(null, traducir(traductorQueResponde("{\"entidad\": \"USUARIOS\", \"filtros\": []}")));
        assertEquals(null, traducir(traductorQueResponde("no sé qué responder")));
    }

    @Test
    void unProveedorCaidoNoRompeLaConsulta() {
        QbeTraductorIa traductor = new QbeTraductorIa(JSON, (instruccion, frase) -> {
            throw new java.net.ConnectException("sin red");
        });
        assertTrue(traductor.traducir("pedidos confirmados", ENTIDADES, List.of(), HOY).isEmpty());
    }

    @Test
    void laInstruccionDescribeEntidadesFechaYAlmacenesSinOtrosDatos() {
        AtomicReference<String> recibida = new AtomicReference<>();
        new QbeTraductorIa(JSON, (instruccion, frase) -> {
            recibida.set(instruccion);
            return "{}";
        }).traducir("stock bajo", ENTIDADES, List.of("Almacén Central", "Depósito Norte"), HOY);

        String instruccion = recibida.get();
        assertTrue(instruccion.contains("INVENTARIO_STOCK"));
        assertTrue(instruccion.contains("tipo = Tipo de Artículo (opciones MATERIA_PRIMA, COMPONENTE, SUBENSAMBLE, PRODUCTO_TERMINADO)"));
        assertTrue(instruccion.contains("Hoy es 2026-10-30, viernes, semana 44 del año 2026."));
        assertTrue(instruccion.contains("Esta semana: 2026-10-26 a 2026-11-01."));
        assertTrue(instruccion.contains("Mes pasado: 2026-09-01 a 2026-09-30."));
        assertTrue(instruccion.contains("Almacenes: Almacén Central, Depósito Norte."));
    }
}
