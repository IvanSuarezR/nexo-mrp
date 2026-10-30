package bo.edu.uagrm.nexomrp.auditoria;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import bo.edu.uagrm.nexomrp.auditoria.AuditoriaDtos.ArchivoCajaNegra;
import bo.edu.uagrm.nexomrp.auditoria.AuditoriaDtos.CajaNegraResponse;
import bo.edu.uagrm.nexomrp.auditoria.AuditoriaDtos.FiltroBitacora;
import bo.edu.uagrm.nexomrp.auditoria.AuditoriaDtos.PaginaBitacora;
import bo.edu.uagrm.nexomrp.auditoria.AuditoriaDtos.RegistroCajaNegra;
import bo.edu.uagrm.nexomrp.auditoria.AuditoriaDtos.RegistroResponse;
import bo.edu.uagrm.nexomrp.auditoria.AuditoriaDtos.VerificacionResponse;
import bo.edu.uagrm.nexomrp.common.ConflictException;
import bo.edu.uagrm.nexomrp.security.UsuarioService;

/**
 * Caja negra de la plataforma (HU-50): registra, consulta y verifica la bitácora encadenada.
 */
@Service
public class AuditoriaService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuditoriaService.class);
    private static final String SEPARADOR = "\u001f";
    private static final int LOTE_VERIFICACION = 500;

    private final RegistroAuditoriaRepository registros;
    private final CadenaAuditoriaRepository cadenas;
    private final BitacoraArchivoService archivos;
    private final UsuarioService usuarioService;
    private final TransactionTemplate transaccionPropia;

    public AuditoriaService(
            RegistroAuditoriaRepository registros,
            CadenaAuditoriaRepository cadenas,
            BitacoraArchivoService archivos,
            UsuarioService usuarioService,
            PlatformTransactionManager transacciones) {
        this.registros = registros;
        this.cadenas = cadenas;
        this.archivos = archivos;
        this.usuarioService = usuarioService;
        this.transaccionPropia = new TransactionTemplate(transacciones);
        this.transaccionPropia.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * Agrega el evento al final de su cadena en una transacción propia. Si falla, la operación del
     * usuario sigue su curso y el error queda en el log de la aplicación.
     */
    public void registrar(EventoAuditoria eventoRecibido) {
        EventoAuditoria evento = conEmpresaDelLogin(eventoRecibido);
        for (int intento = 1; intento <= 2; intento++) {
            try {
                transaccionPropia.executeWithoutResult(estado -> encadenar(evento));
                return;
            } catch (DataIntegrityViolationException e) {
                // Dos instancias crearon a la vez la cabeza de una cadena nueva: se reintenta una vez.
                if (intento == 2) {
                    LOGGER.error("No se pudo registrar en la bitácora: {} {}", evento.metodo(), evento.ruta(), e);
                }
            } catch (RuntimeException e) {
                LOGGER.error("No se pudo registrar en la bitácora: {} {}", evento.metodo(), evento.ruta(), e);
                return;
            }
        }
    }

    /**
     * Un inicio de sesión llega sin token: se anota en la cadena de la empresa del correo para que su
     * Admin lo vea. Los correos inexistentes quedan en la cadena de la plataforma.
     */
    private EventoAuditoria conEmpresaDelLogin(EventoAuditoria e) {
        if (e.idEmpresa() != null || e.usuario() == null || !e.operacion().startsWith("INICIO_SESION")) {
            return e;
        }
        try {
            Long empresa = usuarioService.empresaDeCorreo(e.usuario()).orElse(null);
            return empresa == null ? e : new EventoAuditoria(empresa, e.usuario(), e.fecha(), e.ip(), e.agente(),
                    e.metodo(), e.ruta(), e.operacion(), e.accion(), e.entidad(), e.idEntidad(), e.resultado(),
                    e.datos());
        } catch (RuntimeException ex) {
            return e;
        }
    }

    private void encadenar(EventoAuditoria evento) {
        String clave = CadenaAuditoria.claveDe(evento.idEmpresa());
        CadenaAuditoria cadena = cadenas.bloquear(clave)
                .orElseGet(() -> cadenas.saveAndFlush(new CadenaAuditoria(clave)));
        String hash = calcularHash(cadena.getUltimoHash(), evento);
        RegistroAuditoria registro = registros.save(new RegistroAuditoria(evento, cadena.getUltimoHash(), hash));
        cadena.avanzar(hash);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                archivos.agregar(registro);
            }
        });
    }

    @Transactional(readOnly = true)
    public PaginaBitacora consultar(Long idEmpresa, FiltroBitacora filtro, int pagina, int tamano) {
        Specification<RegistroAuditoria> spec = (raiz, consulta, cb) -> idEmpresa == null
                ? cb.isNull(raiz.get("idEmpresa"))
                : cb.equal(raiz.get("idEmpresa"), idEmpresa);
        if (texto(filtro.usuario())) {
            spec = spec.and((r, q, cb) -> cb.like(cb.lower(r.get("usuario")), "%" + filtro.usuario().trim().toLowerCase() + "%"));
        }
        if (texto(filtro.operacion())) {
            spec = spec.and((r, q, cb) -> cb.equal(r.get("operacion"), filtro.operacion().trim().toUpperCase()));
        }
        if (texto(filtro.ip())) {
            spec = spec.and((r, q, cb) -> cb.like(r.get("ip"), filtro.ip().trim() + "%"));
        }
        if ("EXITO".equalsIgnoreCase(filtro.resultado())) {
            spec = spec.and((r, q, cb) -> cb.lessThan(r.get("resultado"), 400));
        } else if ("ERROR".equalsIgnoreCase(filtro.resultado())) {
            spec = spec.and((r, q, cb) -> cb.greaterThanOrEqualTo(r.get("resultado"), 400));
        }
        if (filtro.desde() != null) {
            Instant desde = filtro.desde().atStartOfDay().toInstant(ZoneOffset.UTC);
            spec = spec.and((r, q, cb) -> cb.greaterThanOrEqualTo(r.get("fecha"), desde));
        }
        if (filtro.hasta() != null) {
            Instant hasta = filtro.hasta().plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
            spec = spec.and((r, q, cb) -> cb.lessThan(r.get("fecha"), hasta));
        }
        int tamanoSeguro = Math.min(Math.max(tamano, 1), 100);
        Page<RegistroAuditoria> resultado = registros.findAll(spec,
                PageRequest.of(Math.max(pagina, 0), tamanoSeguro, Sort.by(Sort.Direction.DESC, "id")));
        return new PaginaBitacora(
                resultado.getContent().stream().map(RegistroResponse::from).toList(),
                resultado.getTotalElements(), resultado.getNumber(), resultado.getSize(), archivos.activo());
    }

    /**
     * Recalcula la cadena desde el inicio. Se rompe si un registro cambió (su hash no coincide), si
     * falta uno (el siguiente ya no apunta al anterior) o si se borró el final (la cabeza no coincide).
     */
    @Transactional(readOnly = true)
    public VerificacionResponse verificar(Long idEmpresa) {
        String anterior = CadenaAuditoria.GENESIS;
        long revisados = 0;
        long ultimoId = 0;
        List<RegistroAuditoria> tramo;
        do {
            tramo = registros.tramoDeCadena(idEmpresa, ultimoId, PageRequest.of(0, LOTE_VERIFICACION));
            for (RegistroAuditoria registro : tramo) {
                if (!registro.getHashAnterior().equals(anterior)) {
                    return VerificacionResponse.rota(revisados, registro.getId(),
                            "El registro no apunta al anterior: falta o se alteró un registro previo.");
                }
                if (!calcularHash(anterior, registro.comoEvento()).equals(registro.getHash())) {
                    return VerificacionResponse.rota(revisados, registro.getId(),
                            "El contenido del registro fue modificado después de guardarse.");
                }
                anterior = registro.getHash();
                ultimoId = registro.getId();
                revisados++;
            }
        } while (tramo.size() == LOTE_VERIFICACION);

        String cabeza = cadenas.findById(CadenaAuditoria.claveDe(idEmpresa))
                .map(CadenaAuditoria::getUltimoHash)
                .orElse(CadenaAuditoria.GENESIS);
        if (!cabeza.equals(anterior)) {
            return VerificacionResponse.rota(revisados, null,
                    "Faltan registros al final de la cadena: el último guardado no coincide con la cabeza.");
        }
        return VerificacionResponse.integra(revisados);
    }

    /**
     * Caja negra: abre la copia cifrada de una cadena y compara cada registro con la base de datos.
     * Si alguien cambió o borró un registro en la base, el archivo (que nunca se reescribe) conserva el
     * original y la diferencia queda a la vista.
     */
    @Transactional(readOnly = true)
    public CajaNegraResponse cajaNegra(Long idEmpresa, int maximo) {
        if (!archivos.activo()) {
            throw new ConflictException(
                    "La bitácora cifrada no está activa en este servidor: configura BITACORA_CLAVE.");
        }
        BitacoraArchivoService.LecturaCajaNegra lectura = archivos.leer(idEmpresa, Math.min(Math.max(maximo, 1), 1000));
        List<Long> ids = lectura.lineas().stream()
                .map(linea -> numero(linea.registro().get("id")))
                .filter(Objects::nonNull)
                .toList();
        Map<Long, RegistroAuditoria> enBase = new HashMap<>();
        registros.findAllById(ids).forEach(registro -> enBase.put(registro.getId(), registro));

        List<RegistroCajaNegra> resultado = new ArrayList<>();
        long coinciden = 0;
        long diferentes = 0;
        long faltan = 0;
        for (BitacoraArchivoService.LineaCajaNegra linea : lectura.lineas()) {
            Map<String, Object> r = linea.registro();
            Long id = numero(r.get("id"));
            String hashArchivo = Objects.toString(r.get("hash"), "");
            RegistroAuditoria base = id == null ? null : enBase.get(id);
            String estado;
            if (base == null || !Objects.equals(base.getIdEmpresa(), idEmpresa)) {
                estado = "FALTA_EN_BASE";
                faltan++;
            } else if (base.getHash().equals(hashArchivo)
                    && calcularHash(base.getHashAnterior(), base.comoEvento()).equals(base.getHash())) {
                estado = "COINCIDE";
                coinciden++;
            } else {
                estado = "DIFERENTE";
                diferentes++;
            }
            Long codigo = numero(r.get("resultado"));
            resultado.add(new RegistroCajaNegra(id, instante(r.get("fecha")), texto(r.get("usuario")),
                    texto(r.get("ip")), texto(r.get("metodo")), texto(r.get("ruta")), texto(r.get("operacion")),
                    codigo == null ? 0 : codigo.intValue(), hashArchivo, estado));
        }
        List<ArchivoCajaNegra> archivosLeidos = lectura.archivos().stream()
                .map(a -> new ArchivoCajaNegra(a.objeto().nombre(), a.objeto().tamano(), a.objeto().actualizado(),
                        a.registros(), a.ilegibles()))
                .toList();
        long ilegibles = lectura.archivos().stream().mapToLong(BitacoraArchivoService.ArchivoLeido::ilegibles).sum();
        return new CajaNegraResponse(archivosLeidos, resultado, coinciden, diferentes, faltan, ilegibles,
                lectura.truncado());
    }

    private static Long numero(Object valor) {
        if (valor instanceof Number n) {
            return n.longValue();
        }
        try {
            return valor == null ? null : Long.valueOf(valor.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Instant instante(Object valor) {
        try {
            return valor == null ? null : Instant.parse(valor.toString());
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String texto(Object valor) {
        return valor == null ? null : valor.toString();
    }

    static String calcularHash(String anterior, EventoAuditoria e) {
        List<String> partes = new ArrayList<>(List.of(anterior, Objects.toString(e.idEmpresa(), ""),
                Objects.toString(e.usuario(), ""), e.fecha().toString(), e.ip(), Objects.toString(e.agente(), ""),
                e.metodo(), e.ruta(), e.operacion(), Objects.toString(e.accion(), ""),
                Objects.toString(e.entidad(), ""), Objects.toString(e.idEntidad(), ""),
                String.valueOf(e.resultado()), Objects.toString(e.datos(), "")));
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha256.digest(String.join(SEPARADOR, partes).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static boolean texto(String valor) {
        return valor != null && !valor.isBlank();
    }
}
