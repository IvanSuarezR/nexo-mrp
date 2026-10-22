package bo.edu.uagrm.nexomrp.saas.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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

            @NotBlank(message = "El método de pago es obligatorio")
            String metodoPago,

            @NotBlank(message = "La referencia de pago es obligatoria")
            String referenciaPago,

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

            String adminTelefono
    ) {
    }

    public record PlanSuscripcionResponse(
            Long id,
            String nombre,
            Integer maxUsuarios,
            Integer maxArticulos,
            Integer maxAlmacenes,
            boolean backupsAutomaticos,
            boolean reportesVozIa,
            BigDecimal precioMensual
    ) {
        public static PlanSuscripcionResponse from(PlanSuscripcion plan) {
            return new PlanSuscripcionResponse(
                    plan.getId(),
                    plan.getNombre(),
                    plan.getMaxUsuarios(),
                    plan.getMaxArticulos(),
                    plan.getMaxAlmacenes(),
                    plan.isBackupsAutomaticos(),
                    plan.isReportesVozIa(),
                    plan.getPrecioMensual()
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
            LocalDate fechaInicio,
            LocalDate fechaFin,
            long diasRestantes,
            ConsumoRecursoDto usuarios,
            ConsumoRecursoDto articulos,
            ConsumoRecursoDto almacenes
    ) {
    }
}
