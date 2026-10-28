package bo.edu.uagrm.nexomrp.auditoria;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import bo.edu.uagrm.nexomrp.common.almacenamiento.AlmacenamientoObjetos;
import jakarta.annotation.PreDestroy;
import tools.jackson.databind.json.JsonMapper;

/**
 * Copia cifrada de la bitácora en archivos (requisito: "preferiblemente un archivo"). Cada registro
 * confirmado se cifra y se acumula; cada {@code app.auditoria.intervalo-volcado} se escribe un archivo
 * nuevo por cadena. Nunca se reescribe un archivo, así el bucket con retención los vuelve inmutables.
 *
 * <p>Ruta: {@code <cadena>/<aaaa>/<mm>/<dd>/<instante>-<uuid>.log}, una línea cifrada por registro.
 */
@Service
public class BitacoraArchivoService {

    private static final Logger LOGGER = LoggerFactory.getLogger(BitacoraArchivoService.class);
    private static final int MAXIMO_PENDIENTES = 200;
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("yyyy/MM/dd").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter INSTANTE =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss.SSS'Z'").withZone(ZoneOffset.UTC);

    private final AlmacenamientoObjetos almacenamiento;
    private final AuditoriaProperties propiedades;
    private final JsonMapper json;
    private final CifradorBitacora cifrador;
    private final Map<String, List<String>> pendientes = new LinkedHashMap<>();

    public BitacoraArchivoService(AlmacenamientoObjetos almacenamiento, AuditoriaProperties propiedades, JsonMapper json) {
        this.almacenamiento = almacenamiento;
        this.propiedades = propiedades;
        this.json = json;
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

    /** Agrega un registro ya confirmado en la base de datos. */
    public void agregar(RegistroAuditoria registro) {
        if (cifrador == null) {
            return;
        }
        String linea = cifrador.cifrar(json.writeValueAsString(comoMapa(registro)));
        String carpeta = carpeta(registro.getIdEmpresa());
        boolean lleno;
        synchronized (pendientes) {
            List<String> lineas = pendientes.computeIfAbsent(carpeta, clave -> new ArrayList<>());
            lineas.add(linea);
            lleno = lineas.size() >= MAXIMO_PENDIENTES;
        }
        if (lleno) {
            volcar();
        }
    }

    /** Escribe un archivo por cadena con lo pendiente. Si el bucket falla, las líneas se reintentan. */
    @Scheduled(fixedDelayString = "${app.auditoria.intervalo-volcado:PT30S}")
    @PreDestroy
    public void volcar() {
        Map<String, List<String>> lote;
        synchronized (pendientes) {
            if (pendientes.isEmpty()) {
                return;
            }
            lote = new LinkedHashMap<>(pendientes);
            pendientes.clear();
        }
        Instant ahora = Instant.now();
        lote.forEach((carpeta, lineas) -> {
            String nombre = propiedades.prefijo() + carpeta + "/" + DIA.format(ahora) + "/" + INSTANTE.format(ahora) + "-"
                    + UUID.randomUUID() + ".log";
            try {
                almacenamiento.guardar(propiedades.bucket(), nombre,
                        (String.join("\n", lineas) + "\n").getBytes(StandardCharsets.UTF_8), "text/plain");
            } catch (RuntimeException e) {
                LOGGER.error("No se pudo escribir el archivo de bitácora {}; se reintentará", nombre, e);
                synchronized (pendientes) {
                    pendientes.computeIfAbsent(carpeta, clave -> new ArrayList<>()).addAll(0, lineas);
                }
            }
        });
    }

    static String carpeta(Long idEmpresa) {
        return idEmpresa == null ? "plataforma" : "empresa-" + idEmpresa;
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
