package bo.edu.uagrm.nexomrp.auditoria;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import bo.edu.uagrm.nexomrp.common.almacenamiento.AlmacenamientoObjetos;
import jakarta.annotation.PreDestroy;
import tools.jackson.databind.json.JsonMapper;

/**
 * Copia cifrada de la bitácora en archivos (requisito: "preferiblemente un archivo"). La copia se arma
 * desde la base de datos a partir del último registro copiado de cada cadena ({@link VolcadoBitacora}):
 * si el almacenamiento falla o el backend se reinicia, la marca no avanza y la siguiente pasada retoma
 * desde ahí. Nunca se reescribe un archivo, así el bucket con retención los vuelve inmutables.
 *
 * <p>Ruta: {@code <cadena>/<aaaa>/<mm>/<dd>/<instante>-<uuid>.log}, una línea cifrada por registro.
 */
@Service
public class BitacoraArchivoService {

    private static final Logger LOGGER = LoggerFactory.getLogger(BitacoraArchivoService.class);
    private static final int MAXIMO_POR_ARCHIVO = 500;
    private static final int ARCHIVOS_POR_PASADA = 20;
    /** Cada tantas pasadas se revisan todas las cadenas, no solo las avisadas por esta instancia. */
    private static final int PASADAS_ENTRE_REVISIONES = 10;
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("yyyy/MM/dd").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter INSTANTE =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss.SSS'Z'").withZone(ZoneOffset.UTC);

    private final AlmacenamientoObjetos almacenamiento;
    private final AuditoriaProperties propiedades;
    private final JsonMapper json;
    private final CifradorBitacora cifrador;
    private final CadenaAuditoriaRepository cadenas;
    private final RegistroAuditoriaRepository registros;
    private final VolcadoBitacoraRepository volcados;
    private final TransactionTemplate transaccion;
    private final Set<String> pendientes = ConcurrentHashMap.newKeySet();
    private final AtomicInteger pasadas = new AtomicInteger();

    public BitacoraArchivoService(AlmacenamientoObjetos almacenamiento, AuditoriaProperties propiedades,
            JsonMapper json, CadenaAuditoriaRepository cadenas, RegistroAuditoriaRepository registros,
            VolcadoBitacoraRepository volcados, PlatformTransactionManager transacciones) {
        this.almacenamiento = almacenamiento;
        this.propiedades = propiedades;
        this.json = json;
        this.cadenas = cadenas;
        this.registros = registros;
        this.volcados = volcados;
        this.transaccion = new TransactionTemplate(transacciones);
        this.transaccion.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        if (propiedades.clave() == null || propiedades.clave().isBlank()) {
            LOGGER.warn("Sin BITACORA_CLAVE: la bitácora se guarda en la base de datos pero no en archivos cifrados.");
            this.cifrador = null;
        } else {
            this.cifrador = new CifradorBitacora(propiedades.clave());
        }
    }

    public boolean activo() {
        return cifrador != null;
    }

    /** Avisa que la cadena del registro (ya confirmado en la base de datos) tiene algo nuevo que copiar. */
    public void agregar(RegistroAuditoria registro) {
        if (cifrador != null) {
            pendientes.add(CadenaAuditoria.claveDe(registro.getIdEmpresa()));
        }
    }

    /** Copia a archivos lo que falte de cada cadena. Lo que no se pudo escribir se reintenta después. */
    @Scheduled(fixedDelayString = "${app.auditoria.intervalo-volcado:PT30S}")
    @PreDestroy
    public void volcar() {
        if (cifrador == null) {
            return;
        }
        Set<String> claves = new LinkedHashSet<>(pendientes);
        pendientes.removeAll(claves);
        // La primera pasada y luego cada tanto se revisan todas: cubre lo que dejó un reinicio u otra instancia.
        if (pasadas.getAndIncrement() % PASADAS_ENTRE_REVISIONES == 0) {
            cadenas.findAll().forEach(cadena -> claves.add(cadena.getClave()));
        }
        for (String clave : claves) {
            try {
                int archivos = 0;
                while (archivos < ARCHIVOS_POR_PASADA && copiarTramo(clave)) {
                    archivos++;
                }
                if (archivos == ARCHIVOS_POR_PASADA) {
                    pendientes.add(clave);
                }
            } catch (RuntimeException e) {
                pendientes.add(clave);
                LOGGER.error("No se pudo copiar la bitácora de {} a archivos; se reintentará", clave, e);
            }
        }
    }

    /** Escribe el siguiente tramo de la cadena y avanza la marca; devuelve false si no había nada. */
    private boolean copiarTramo(String clave) {
        Boolean copiado = transaccion.execute(estado -> {
            VolcadoBitacora volcado = volcados.bloquear(clave)
                    .orElseGet(() -> volcados.saveAndFlush(new VolcadoBitacora(clave)));
            List<RegistroAuditoria> tramo = registros.tramoDeCadena(CadenaAuditoria.idEmpresaDe(clave),
                    volcado.getUltimoId(), PageRequest.of(0, MAXIMO_POR_ARCHIVO));
            if (tramo.isEmpty()) {
                return false;
            }
            String contenido = tramo.stream()
                    .map(registro -> cifrador.cifrar(json.writeValueAsString(comoMapa(registro))))
                    .collect(Collectors.joining("\n", "", "\n"));
            Instant ahora = Instant.now();
            String nombre = propiedades.prefijo() + carpeta(tramo.getFirst().getIdEmpresa()) + "/" + DIA.format(ahora)
                    + "/" + INSTANTE.format(ahora) + "-" + UUID.randomUUID() + ".log";
            // Si la escritura falla, la excepción revierte la transacción y la marca queda donde estaba.
            almacenamiento.guardar(propiedades.bucket(), nombre, contenido.getBytes(StandardCharsets.UTF_8), "text/plain");
            volcado.avanzar(tramo.getLast().getId());
            return true;
        });
        return Boolean.TRUE.equals(copiado);
    }

    static String carpeta(Long idEmpresa) {
        return idEmpresa == null ? "plataforma" : "empresa-" + idEmpresa;
    }

    /** Línea descifrada de un archivo: el registro tal como se copió. */
    record LineaCajaNegra(String archivo, Map<String, Object> registro) {
    }

    /** Archivo de la cadena con cuántas líneas se descifraron y cuántas no (alteradas o de otra clave). */
    record ArchivoLeido(AlmacenamientoObjetos.ObjetoAlmacenado objeto, int registros, int ilegibles) {
    }

    record LecturaCajaNegra(List<ArchivoLeido> archivos, List<LineaCajaNegra> lineas, boolean truncado) {
    }

    /**
     * Abre la copia cifrada de una cadena, del archivo más reciente hacia atrás, hasta juntar
     * {@code maximo} registros. Una línea que no se puede descifrar se cuenta como ilegible: alguien la
     * cambió o se cifró con otra clave.
     */
    LecturaCajaNegra leer(Long idEmpresa, int maximo) {
        if (cifrador == null) {
            throw new IllegalStateException("La bitácora cifrada no está activa.");
        }
        String prefijo = propiedades.prefijo() + carpeta(idEmpresa) + "/";
        List<AlmacenamientoObjetos.ObjetoAlmacenado> objetos = almacenamiento.listar(propiedades.bucket(), prefijo);
        List<ArchivoLeido> leidos = new java.util.ArrayList<>();
        List<LineaCajaNegra> lineas = new java.util.ArrayList<>();
        boolean truncado = false;
        for (int i = objetos.size() - 1; i >= 0; i--) {
            if (lineas.size() >= maximo) {
                truncado = true;
                break;
            }
            AlmacenamientoObjetos.ObjetoAlmacenado objeto = objetos.get(i);
            String contenido = new String(almacenamiento.leer(propiedades.bucket(), objeto.nombre()),
                    StandardCharsets.UTF_8);
            List<String> textos = contenido.lines().filter(linea -> !linea.isBlank()).toList();
            int registros = 0;
            int ilegibles = 0;
            // Dentro de un archivo, las líneas van del registro más antiguo al más reciente.
            for (int j = textos.size() - 1; j >= 0; j--) {
                try {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> registro = json.readValue(cifrador.descifrar(textos.get(j)), Map.class);
                    registros++;
                    if (lineas.size() < maximo) {
                        lineas.add(new LineaCajaNegra(objeto.nombre(), registro));
                    } else {
                        truncado = true;
                    }
                } catch (RuntimeException e) {
                    ilegibles++;
                }
            }
            leidos.add(new ArchivoLeido(objeto, registros, ilegibles));
        }
        return new LecturaCajaNegra(leidos, lineas, truncado);
    }

    private static Map<String, Object> comoMapa(RegistroAuditoria r) {
        Map<String, Object> mapa = new LinkedHashMap<>();
        mapa.put("id", r.getId());
        mapa.put("idEmpresa", r.getIdEmpresa());
        mapa.put("usuario", r.getUsuario());
        mapa.put("fecha", r.getFecha().toString());
        mapa.put("ip", r.getIp());
        mapa.put("agente", r.getAgente());
        mapa.put("metodo", r.getMetodo());
        mapa.put("ruta", r.getRuta());
        mapa.put("operacion", r.getOperacion());
        mapa.put("accion", r.getAccion());
        mapa.put("entidad", r.getEntidad());
        mapa.put("idEntidad", r.getIdEntidad());
        mapa.put("resultado", r.getResultado());
        mapa.put("datos", r.getDatos());
        mapa.put("hashAnterior", r.getHashAnterior());
        mapa.put("hash", r.getHash());
        return mapa;
    }
}
