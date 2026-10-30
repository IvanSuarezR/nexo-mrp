package bo.edu.uagrm.nexomrp.saas.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;
import bo.edu.uagrm.nexomrp.saas.model.SolicitudUpgrade;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class SaasDtos {

    private SaasDtos() {
    }

    public record RegistroEmpresaRequest(
            @NotBlank(message = "El NIT es obligatorio")
            String nit,

            @NotBlank(message = "La razón social es obligatoria")
            @Size(max = 150)
            String razonSocial,

            String codigoEmpresa,

            String dominioSlug,

            String tipoRubro,

            @NotNull(message = "El ID del plan es obligatorio")
            Long planId,

            // Opcional: el plan GRATIS no requiere método ni comprobante de pago.
            String metodoPago,

            String referenciaPago,

            // Alias de referenciaPago usado por el frontend.
            String comprobantePago,

            @NotBlank(message = "El nombre del administrador es obligatorio")
            @Size(max = 100)
            String adminNombre,

            @NotBlank(message = "El apellido del administrador es obligatorio")
            @Size(max = 100)
            String adminApellido,

            @NotBlank(message = "El correo del administrador es obligatorio")
            @Email(message = "Formato de correo inválido")
            @Size(max = 150)
            String adminEmail,

            @NotBlank(message = "La contraseña es obligatoria")
            @Size(min = 8, max = 100, message = "La contraseña debe tener al menos 8 caracteres")
            String adminPassword,

            @Size(max = 30, message = "El teléfono del administrador no puede superar 30 caracteres")
            String adminTelefono,

            String periodicidad,

            // Id del PaymentIntent de Stripe (obligatorio cuando metodoPago = TARJETA).
            String paymentIntentId,

            // Cuestionario de Onboarding Fabril (Opcional)
            Integer diasLaborales,
            Integer turnosTrabajo,
            Integer horizonteSemanas,
            String tipoManufactura,
            String tamanoPersonal,

            // Contacto corporativo; si no se envían, se usan el correo y el teléfono del administrador.
            @Email(message = "Formato de correo corporativo inválido")
            @Size(max = 150)
            String correoEmpresa,

            @Pattern(regexp = "^$|^[0-9+()\s-]{6,30}$", message = "El teléfono solo admite dígitos, espacios, +, - y paréntesis")
            String telefonoEmpresa,

            @Size(max = 100)
            String ciudad
    ) {
        public RegistroEmpresaRequest(
                String nit, String razonSocial, String codigoEmpresa, String dominioSlug, String tipoRubro,
                Long planId, String metodoPago, String referenciaPago, String comprobantePago,
                String adminNombre, String adminApellido, String adminEmail, String adminPassword,
                String adminTelefono, String periodicidad, String paymentIntentId) {
            this(nit, razonSocial, codigoEmpresa, dominioSlug, tipoRubro, planId, metodoPago, referenciaPago,
                 comprobantePago, adminNombre, adminApellido, adminEmail, adminPassword, adminTelefono,
                 periodicidad, paymentIntentId, 5, 1, 12, "POR_LOTES", null, null, null, null);
        }
    }

    public record PlanSuscripcionResponse(
            Long id,
            String nombre,
            String descripcion,
            Integer maxUsuarios,
            Integer maxArticulos,
            Integer maxAlmacenes,
            boolean backupsAutomaticos,
            boolean reportesVozIa,
            BigDecimal precioMensual,
            BigDecimal precioAnual,
            List<String> caracteristicas,
            List<String> modulos
    ) {
        public static PlanSuscripcionResponse from(PlanSuscripcion plan) {
            return from(plan, null, null);
        }

        public static PlanSuscripcionResponse from(PlanSuscripcion plan, String descripcion, List<String> caracteristicas) {
            return new PlanSuscripcionResponse(
                    plan.getId(),
                    plan.getNombre(),
                    descripcion,
                    plan.getMaxUsuarios(),
                    plan.getMaxArticulos(),
                    plan.getMaxAlmacenes(),
                    plan.isBackupsAutomaticos(),
                    plan.isReportesVozIa(),
                    plan.getPrecioMensual(),
                    plan.getPrecioAnual(),
                    caracteristicas != null ? caracteristicas : List.of(),
                    plan.getModulos() != null ? plan.getModulos().stream().sorted().toList() : List.of()
            );
        }
    }

    public record CuestionarioOnboardingResponse(
            Long id,
            Long idEmpresa,
            String rubro,
            int diasLaborales,
            int turnosTrabajo,
            int horizonteSemanas,
            String tipoManufactura,
            String tamanoPersonal
    ) {
        public static CuestionarioOnboardingResponse from(bo.edu.uagrm.nexomrp.saas.model.CuestionarioOnboarding c) {
            return new CuestionarioOnboardingResponse(
                    c.getId(),
                    c.getIdEmpresa(),
                    c.getRubro(),
                    c.getDiasLaborales(),
                    c.getTurnosTrabajo(),
                    c.getHorizonteSemanas(),
                    c.getTipoManufactura(),
                    c.getTamanoPersonal()
            );
        }
    }

    public record ConsumoRecursoDto(
            long usados,
            Integer limite,
            boolean ilimitado
    ) {
    }

    public record MiSuscripcionResponse(
            PlanSuscripcionResponse plan,
            String estado,
            String periodicidad,
            LocalDate fechaInicio,
            LocalDate fechaFin,
            Long diasRestantes,
            ConsumoRecursoDto usuarios,
            ConsumoRecursoDto articulos,
            ConsumoRecursoDto almacenes,
            SolicitudUpgradeResponse solicitudUpgradePendiente
    ) {
    }

    public record CrearPaymentIntentRequest(
            @NotNull(message = "El ID del plan es obligatorio")
            Long planId,

            @NotBlank(message = "La periodicidad es obligatoria")
            String periodicidad,

            // Obligatorio en el registro público (no hay empresa autenticada aún).
            @Email(message = "Formato de correo inválido")
            String email,

            Long empresaId
    ) {
    }

    public record InfoPagoQrResponse(
            BigDecimal monto,
            String moneda,
            String banco,
            String numeroCuenta,
            String titular,
            String glosa,
            String qrPayload
    ) {
    }

    public record PaymentIntentResponse(
            String paymentIntentId,
            String clientSecret,
            BigDecimal amount,
            String currency,
            boolean simulated,
            String publicKey
    ) {
    }

    public record StripeConfigResponse(
            boolean simulated,
            String publicKey,
            String currency
    ) {
    }

    public record SolicitudUpgradeResponse(
            Long id,
            Long planSolicitadoId,
            String planSolicitadoNombre,
            String periodicidad,
            BigDecimal monto,
            String metodoPago,
            String referenciaPago,
            String estado,
            OffsetDateTime fechaSolicitud,
            OffsetDateTime fechaResolucion,
            String motivoRechazo
    ) {
        public static SolicitudUpgradeResponse from(SolicitudUpgrade solicitud) {
            PlanSuscripcion plan = solicitud.getPlanSolicitado();
            return new SolicitudUpgradeResponse(
                    solicitud.getId(),
                    plan == null ? null : plan.getId(),
                    plan == null ? null : plan.getNombre(),
                    solicitud.getPeriodicidad(),
                    solicitud.getMonto(),
                    solicitud.getMetodoPago(),
                    solicitud.getReferenciaPago(),
                    solicitud.getEstado(),
                    solicitud.getFechaSolicitud(),
                    solicitud.getFechaResolucion(),
                    solicitud.getMotivoRechazo());
        }
    }

    public record UpgradePlanRequest(
            @NotNull(message = "El nuevo plan es obligatorio")
            Long nuevoPlanId,

            @NotBlank(message = "La periodicidad es obligatoria")
            String periodicidad,

            // TARJETA (por defecto), QR o TRANSFERENCIA.
            String metodoPago,

            String paymentIntentId,

            String comprobantePago
    ) {
    }

    public record TenantResumenDto(
            Long idEmpresa,
            String razonSocial,
            String nit,
            String ciudad,
            String correoContacto,
            String telefono,
            LocalDate fechaRegistro,
            String adminNombre,
            String adminEmail,
            String planActual,
            String periodicidad,
            String estadoSuscripcion,
            LocalDate fechaVencimiento,
            long totalUsuarios,
            long totalArticulos,
            SolicitudUpgradeResponse solicitudUpgradePendiente
    ) {
    }

    /** Indicadores globales de la plataforma para el Super Admin (respetan los filtros aplicados). */
    public record ReportePlataformaResponse(
            LocalDate fecha,
            long empresas,
            long empresasActivas,
            long usuarios,
            long articulos,
            BigDecimal ingresoMensualEstimado,
            long vencenEn30Dias,
            long nuevasEn30Dias,
            List<ConteoPlataforma> porPlan,
            List<ConteoPlataforma> porEstado
    ) {
    }

    public record ConteoPlataforma(String clave, long empresas) {
    }

    public record RechazarPagoRequest(
            @NotBlank(message = "El motivo del rechazo es obligatorio")
            @Size(max = 500, message = "El motivo no puede superar 500 caracteres")
            String motivo
    ) {
    }

    public record CambiarEstadoTenantRequest(
            @NotBlank(message = "El nuevo estado es obligatorio")
            @Pattern(
                    regexp = "(?i)ACTIVA|VENCIDA|CANCELADA|SUSPENDIDA|PENDIENTE_VERIFICACION",
                    message = "El estado debe ser ACTIVA, VENCIDA, CANCELADA, SUSPENDIDA o PENDIENTE_VERIFICACION")
            String nuevoEstado,

            @NotBlank(message = "El motivo es obligatorio")
            @Size(max = 500, message = "El motivo no puede superar 500 caracteres")
            String motivo
    ) {
    }

    /** Detalle de una empresa para la consola del Super Admin: cuenta, plan, consumo e historial. */
    public record TenantDetalleResponse(
            TenantResumenDto resumen,
            String codigoEmpresa,
            String rubro,
            SuscripcionDetalle suscripcion,
            List<UsoRecurso> uso,
            List<String> modulos,
            List<MovimientoSuscripcion> historial,
            List<SolicitudUpgradeResponse> solicitudes
    ) {
    }

    public record SuscripcionDetalle(
            Long idSuscripcion,
            Long idPlan,
            String plan,
            String periodicidad,
            String estado,
            String estadoPago,
            LocalDate fechaInicio,
            LocalDate fechaFin,
            String metodoPago,
            BigDecimal montoPagado,
            String referenciaPago
    ) {
    }

    /** Recursos usados frente al límite del plan; {@code limite} null significa ilimitado. */
    public record UsoRecurso(String recurso, long usados, Integer limite) {
    }

    /** Cambio registrado en la suscripción (pagos, aprobaciones, ajustes del Super Admin). */
    public record MovimientoSuscripcion(
            Long id,
            OffsetDateTime fecha,
            String accion,
            String estadoAnterior,
            String estadoNuevo,
            String estadoPagoNuevo,
            String motivo,
            String ipOrigen
    ) {
    }

    /**
     * Ajuste directo del Super Admin: cambia el plan (a uno superior o inferior), la periodicidad o la
     * vigencia sin pasar por un pago, por ejemplo para una cortesía o una corrección.
     */
    public record ModificarSuscripcionRequest(
            @NotNull(message = "Elige el plan")
            Long planId,

            @NotBlank(message = "Elige la periodicidad")
            @Pattern(regexp = "MENSUAL|ANUAL", message = "La periodicidad debe ser MENSUAL o ANUAL")
            String periodicidad,

            LocalDate fechaFin,

            @NotBlank(message = "Escribe el motivo del ajuste")
            @Size(max = 500, message = "El motivo no puede superar 500 caracteres")
            String motivo
    ) {
    }

    public record CambiarEstadoMiembroRequest(
            @NotNull(message = "Indica si la cuenta queda activa")
            Boolean activo,

            @NotBlank(message = "Escribe el motivo")
            @Size(max = 500, message = "El motivo no puede superar 500 caracteres")
            String motivo
    ) {
    }
}
