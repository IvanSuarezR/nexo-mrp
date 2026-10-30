package bo.edu.uagrm.nexomrp.auditoria;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class AuditoriaDtos {

    private AuditoriaDtos() {
    }

    /**
     * @param resultado {@code EXITO} (HTTP menor a 400) o {@code ERROR}.
     */
    public record FiltroBitacora(
            String usuario,
            String operacion,
            String ip,
            String resultado,
            LocalDate desde,
            LocalDate hasta) {
    }

    public record RegistroResponse(
            Long id,
            Instant fecha,
            String usuario,
            String ip,
            String agente,
            String metodo,
            String ruta,
            String operacion,
            String accion,
            String entidad,
            String idEntidad,
            int resultado,
            String datos,
            String hash) {

        static RegistroResponse from(RegistroAuditoria r) {
            return new RegistroResponse(r.getId(), r.getFecha(), r.getUsuario(), r.getIp(), r.getAgente(),
                    r.getMetodo(), r.getRuta(), r.getOperacion(), r.getAccion(), r.getEntidad(), r.getIdEntidad(),
                    r.getResultado(), r.getDatos(), r.getHash());
        }
    }

    /**
     * @param archivosCifrados {@code true} si además se escriben archivos cifrados en el bucket.
     */
    public record PaginaBitacora(
            List<RegistroResponse> registros,
            long total,
            int pagina,
            int tamano,
            boolean archivosCifrados) {
    }

    /**
     * @param registroRoto primer registro donde falla la cadena; {@code null} si está íntegra o si
     *                     faltan registros al final.
     */
    public record VerificacionResponse(
            boolean integra,
            long registrosVerificados,
            Long registroRoto,
            String detalle) {

        static VerificacionResponse integra(long revisados) {
            return new VerificacionResponse(true, revisados, null,
                    revisados == 0 ? "La bitácora aún no tiene registros." : "La cadena de hashes está íntegra.");
        }

        static VerificacionResponse rota(long revisados, Long registro, String detalle) {
            return new VerificacionResponse(false, revisados, registro, detalle);
        }
    }

    /** La clave de la bitácora en Base64 (la de {@code BITACORA_CLAVE}). */
    public record DesbloqueoRequest(
            @jakarta.validation.constraints.NotBlank(message = "Escribe la clave de la bitácora")
            @jakarta.validation.constraints.Size(max = 200) String clave) {
        @Override
        public String toString() {
            return "DesbloqueoRequest[clave=[REDACTED]]";
        }
    }

    /** Pase firmado para consultar las bitácoras de las empresas sin volver a escribir la clave. */
    public record PaseResponse(String pase, Instant venceEn) {
        @Override
        public String toString() {
            return "PaseResponse[pase=[REDACTED], venceEn=" + venceEn + "]";
        }
    }

    /** Archivo cifrado de la caja negra y cuántas líneas se pudieron descifrar. */
    public record ArchivoCajaNegra(String nombre, long tamano, Instant actualizado, int registros, int ilegibles) {
    }

    /**
     * @param estado COINCIDE (la base de datos guarda lo mismo que el archivo), DIFERENTE (el registro
     *               de la base cambió después de copiarse) o FALTA_EN_BASE (se borró de la base).
     */
    public record RegistroCajaNegra(
            Long id,
            Instant fecha,
            String usuario,
            String ip,
            String metodo,
            String ruta,
            String operacion,
            int resultado,
            String hash,
            String estado) {
    }

    /**
     * Lectura de la copia cifrada de una cadena, del registro más reciente al más antiguo.
     *
     * @param truncado {@code true} si hay más registros que los mostrados.
     */
    public record CajaNegraResponse(
            List<ArchivoCajaNegra> archivos,
            List<RegistroCajaNegra> registros,
            long coinciden,
            long diferentes,
            long faltanEnBase,
            long lineasIlegibles,
            boolean truncado) {
    }
}
