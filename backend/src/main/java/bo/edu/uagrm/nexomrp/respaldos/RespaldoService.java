package bo.edu.uagrm.nexomrp.respaldos;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import bo.edu.uagrm.nexomrp.common.BadRequestException;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.common.NotFoundException;
import bo.edu.uagrm.nexomrp.common.almacenamiento.AlmacenamientoObjetos;
import bo.edu.uagrm.nexomrp.respaldos.RespaldoDtos.ProgramacionRequest;
import bo.edu.uagrm.nexomrp.respaldos.RespaldoDtos.ProgramacionResponse;
import bo.edu.uagrm.nexomrp.respaldos.RespaldoDtos.RespaldoResponse;
import bo.edu.uagrm.nexomrp.respaldos.RespaldoDtos.RestauracionResponse;
import bo.edu.uagrm.nexomrp.saas.service.SaasService;

/**
 * Respaldo y restauración de los datos de cada empresa (HU-53). Los archivos van al bucket de
 * respaldos con su suma SHA-256; al restaurar se comprueba la suma antes de tocar la base.
 */
@Service
public class RespaldoService {

    static final String TODOS = "TODOS";
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("yyyy/MM/dd").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter INSTANTE =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    private final MotorRespaldo motor;
    private final RespaldoEmpresaRepository respaldos;
    private final ProgramacionRespaldoRepository programaciones;
    private final AlmacenamientoObjetos almacenamiento;
    private final RespaldoProperties propiedades;
    private final SaasService saasService;

    public RespaldoService(
            MotorRespaldo motor,
            RespaldoEmpresaRepository respaldos,
            ProgramacionRespaldoRepository programaciones,
            AlmacenamientoObjetos almacenamiento,
            RespaldoProperties propiedades,
            SaasService saasService) {
        this.motor = motor;
        this.respaldos = respaldos;
        this.programaciones = programaciones;
        this.almacenamiento = almacenamiento;
        this.propiedades = propiedades;
        this.saasService = saasService;
    }

    @Transactional(readOnly = true)
    public List<RespaldoResponse> listar(Long idEmpresa) {
        return respaldos.findByIdEmpresaOrderByCreadoEnDesc(idEmpresa).stream().map(RespaldoResponse::from).toList();
    }

    @Transactional
    public RespaldoResponse generar(Long idEmpresa, List<ModuloRespaldo> elegidos, String tipo, String usuario) {
        List<ModuloRespaldo> modulos = normalizar(elegidos);
        MotorRespaldo.Exportacion exportacion = motor.exportar(idEmpresa, modulos);
        Instant ahora = Instant.now();
        String archivo = propiedades.prefijo() + "empresa-" + idEmpresa + "/" + DIA.format(ahora) + "/"
                + INSTANTE.format(ahora) + "-" + tipo.toLowerCase() + "-" + UUID.randomUUID() + ".json.gz";
        almacenamiento.guardar(propiedades.bucket(), archivo, exportacion.contenido(), "application/gzip");
        RespaldoEmpresa respaldo = respaldos.save(new RespaldoEmpresa(idEmpresa, tipo, archivo,
                sha256(exportacion.contenido()), etiqueta(modulos), exportacion.contenido().length,
                exportacion.registros(), usuario));
        return RespaldoResponse.from(respaldo);
    }

    /** Todo ocurre en una sola transacción: si algo falla, los datos quedan como estaban. */
    @Transactional
    public RestauracionResponse restaurar(Long idEmpresa, Long idRespaldo, String modo, List<ModuloRespaldo> elegidos) {
        long inicio = System.currentTimeMillis();
        RespaldoEmpresa respaldo = buscar(idEmpresa, idRespaldo);
        List<ModuloRespaldo> disponibles = modulosDe(respaldo);
        boolean completa = "COMPLETA".equals(modo);
        List<ModuloRespaldo> modulos;
        if (completa) {
            if (!TODOS.equals(respaldo.getModulos())) {
                throw new BadRequestException(
                        "La restauración completa necesita un respaldo de todos los módulos; este es parcial.");
            }
            modulos = disponibles;
        } else {
            modulos = normalizar(elegidos == null || elegidos.isEmpty() ? disponibles : elegidos);
            List<ModuloRespaldo> faltantes = modulos.stream().filter(m -> !disponibles.contains(m)).toList();
            if (!faltantes.isEmpty()) {
                throw new BadRequestException("El respaldo no incluye: " + etiqueta(faltantes));
            }
        }
        byte[] contenido = almacenamiento.leer(propiedades.bucket(), respaldo.getArchivo());
        if (respaldo.getChecksum() != null && !respaldo.getChecksum().equals(sha256(contenido))) {
            throw new ConflictException("El archivo del respaldo no coincide con su suma SHA-256: no se restaura.");
        }
        Map<ModuloRespaldo, Integer> filas;
        try {
            filas = motor.restaurar(idEmpresa, contenido, modulos, completa);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new ConflictException("Estos módulos dependen de datos de otros módulos que cambiaron después del "
                    + "respaldo. Restaura también esos módulos o haz una restauración completa. No se cambió nada.");
        }
        Map<String, Integer> filasPorModulo = new LinkedHashMap<>();
        filas.forEach((modulo, cantidad) -> filasPorModulo.put(modulo.getNombre(), cantidad));
        int total = filas.values().stream().mapToInt(Integer::intValue).sum();
        return new RestauracionResponse(modo, modulos.stream().map(Enum::name).toList(), filasPorModulo, total,
                System.currentTimeMillis() - inicio);
    }

    @Transactional(readOnly = true)
    public ArchivoRespaldo descargar(Long idEmpresa, Long idRespaldo) {
        RespaldoEmpresa respaldo = buscar(idEmpresa, idRespaldo);
        String nombre = respaldo.getArchivo().substring(respaldo.getArchivo().lastIndexOf('/') + 1);
        return new ArchivoRespaldo(nombre, almacenamiento.leer(propiedades.bucket(), respaldo.getArchivo()));
    }

    public record ArchivoRespaldo(String nombre, byte[] contenido) {
    }

    @Transactional
    public void eliminar(Long idEmpresa, Long idRespaldo) {
        RespaldoEmpresa respaldo = buscar(idEmpresa, idRespaldo);
        almacenamiento.eliminar(propiedades.bucket(), respaldo.getArchivo());
        respaldos.delete(respaldo);
    }

    @Transactional(readOnly = true)
    public ProgramacionResponse programacion(Long idEmpresa) {
        ProgramacionRespaldo programacion = programaciones.findById(idEmpresa).orElseGet(() -> new ProgramacionRespaldo(idEmpresa));
        return new ProgramacionResponse(saasService.permiteRespaldosAutomaticos(idEmpresa), programacion.isActivo(),
                programacion.getFrecuencia(), programacion.getHora(), programacion.getRetener(),
                programacion.getUltimoRespaldo());
    }

    @Transactional
    public ProgramacionResponse programar(Long idEmpresa, ProgramacionRequest request, String usuario) {
        if (request.activo() && !saasService.permiteRespaldosAutomaticos(idEmpresa)) {
            throw new ConflictException("Tu plan no incluye respaldos automáticos. Puedes generar respaldos manuales "
                    + "o cambiar a un plan de pago.");
        }
        ProgramacionRespaldo programacion = programaciones.findById(idEmpresa).orElseGet(() -> new ProgramacionRespaldo(idEmpresa));
        programacion.actualizar(request.activo(), request.frecuencia(), request.hora(), request.retener(), usuario);
        programaciones.save(programacion);
        return programacion(idEmpresa);
    }

    /** Conserva los últimos {@code retener} respaldos automáticos y elimina los anteriores. */
    @Transactional
    public int podarAutomaticos(Long idEmpresa, int retener) {
        List<RespaldoEmpresa> automaticos =
                respaldos.findByIdEmpresaAndTipoOrderByCreadoEnDesc(idEmpresa, RespaldoEmpresa.AUTOMATICO);
        List<RespaldoEmpresa> sobrantes = automaticos.stream().skip(retener).toList();
        for (RespaldoEmpresa respaldo : sobrantes) {
            almacenamiento.eliminar(propiedades.bucket(), respaldo.getArchivo());
            respaldos.delete(respaldo);
        }
        return sobrantes.size();
    }

    private RespaldoEmpresa buscar(Long idEmpresa, Long idRespaldo) {
        return respaldos.findByIdAndIdEmpresa(idRespaldo, idEmpresa)
                .orElseThrow(() -> new NotFoundException("Respaldo no encontrado"));
    }

    private static List<ModuloRespaldo> normalizar(List<ModuloRespaldo> elegidos) {
        if (elegidos == null || elegidos.isEmpty()) {
            return List.of(ModuloRespaldo.values());
        }
        // Siempre en el orden de dependencias, sin repetidos.
        return Arrays.stream(ModuloRespaldo.values()).filter(elegidos::contains).toList();
    }

    private static List<ModuloRespaldo> modulosDe(RespaldoEmpresa respaldo) {
        return TODOS.equals(respaldo.getModulos())
                ? List.of(ModuloRespaldo.values())
                : Arrays.stream(respaldo.getModulos().split(",")).map(ModuloRespaldo::valueOf).toList();
    }

    private static String etiqueta(List<ModuloRespaldo> modulos) {
        return modulos.size() == ModuloRespaldo.values().length
                ? TODOS
                : String.join(",", modulos.stream().map(Enum::name).toList());
    }

    static String sha256(byte[] datos) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(datos));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
