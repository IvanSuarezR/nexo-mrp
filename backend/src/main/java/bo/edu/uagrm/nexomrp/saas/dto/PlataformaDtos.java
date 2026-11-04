package bo.edu.uagrm.nexomrp.saas.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Lo que el Super Admin administra de la plataforma: planes, ajustes, pagos y altas de empresas. */
public final class PlataformaDtos {

    private PlataformaDtos() {
    }

    /** Plan en la consola: incluye los retirados del catálogo y cuántas empresas lo usan. */
    public record PlanAdminResponse(
            Long id,
            String nombre,
            String descripcion,
            Integer maxUsuarios,
            Integer maxAlmacenes,
            Integer maxArticulos,
            BigDecimal precioMensual,
            BigDecimal precioAnual,
            boolean backupsAutomaticos,
            boolean activo,
            Set<String> modulos,
            long empresas) {
    }

    /** Un límite vacío significa ilimitado. El nombre es el código del plan y solo se elige al crearlo. */
    public record GuardarPlanRequest(
            @Size(max = 50) @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_ ]{2,49}$",
                    message = "El nombre lleva letras, números o espacios (de 3 a 50).") String nombre,
            @Size(max = 300) String descripcion,
            @Min(value = 1, message = "El límite de usuarios debe ser al menos 1.") Integer maxUsuarios,
            @Min(value = 1, message = "El límite de almacenes debe ser al menos 1.") Integer maxAlmacenes,
            @Min(value = 1, message = "El límite de artículos debe ser al menos 1.") Integer maxArticulos,
            @NotNull(message = "El precio mensual es obligatorio.") @DecimalMin("0.00") BigDecimal precioMensual,
            @NotNull(message = "El precio anual es obligatorio.") @DecimalMin("0.00") BigDecimal precioAnual,
            boolean backupsAutomaticos,
            boolean activo,
            @NotNull Set<String> modulos) {
    }

    public record ModuloPlanResponse(String codigo, String nombre, String descripcion) {
    }

    /** Lo que se cambia sin desplegar. Texto de aviso vacío: no se muestra ningún aviso. */
    public record AjustesPlataforma(
            @NotBlank(message = "El banco es obligatorio.") @Size(max = 100) String banco,
            @NotBlank(message = "La cuenta es obligatoria.") @Size(max = 60) String cuenta,
            @NotBlank(message = "El titular es obligatorio.") @Size(max = 100) String titular,
            boolean aprobarComprobantes,
            boolean registroAbierto,
            @Size(max = 300) String avisoTexto,
            @Pattern(regexp = "INFO|ALERTA", message = "El tipo de aviso debe ser INFO o ALERTA.") String avisoTipo,
            @Email(message = "El correo de soporte no es válido.") @Size(max = 150) String correoSoporte) {
    }

    /** Lo que vive en secretos y variables del despliegue: se muestra, no se cambia desde la web. */
    public record ServicioPlataforma(String nombre, boolean activo, String detalle, String comoCambiarlo) {
    }

    public record AjustesResponse(AjustesPlataforma ajustes, String monedaCobro, List<ServicioPlataforma> servicios) {
    }

    /** Lo único de los ajustes que ven todos: el aviso, si se puede registrar una empresa y el soporte. */
    public record PlataformaPublica(String avisoTexto, String avisoTipo, boolean registroAbierto, String correoSoporte) {
    }

    /** Movimiento de cobro de cualquier empresa, para la consola. */
    public record MovimientoPago(
            Long id,
            OffsetDateTime fecha,
            Long idEmpresa,
            String empresa,
            String accion,
            String estadoNuevo,
            String estadoPagoNuevo,
            String detalle) {
    }

    /** Alta de una empresa con su Admin desde la consola, sin pasar por un pago. */
    public record CrearEmpresaRequest(
            @NotBlank(message = "El NIT es obligatorio.") @Size(max = 50) String nit,
            @NotBlank(message = "La razón social es obligatoria.") @Size(max = 150) String razonSocial,
            @Size(max = 50) String tipoRubro,
            @Size(max = 100) String ciudad,
            @Email(message = "El correo de la empresa no es válido.") @Size(max = 150) String correoEmpresa,
            @Size(max = 30) String telefonoEmpresa,
            @NotNull(message = "Elige el plan.") Long planId,
            @Pattern(regexp = "MENSUAL|ANUAL", message = "La periodicidad debe ser MENSUAL o ANUAL.") String periodicidad,
            LocalDate fechaFin,
            @NotBlank(message = "El nombre del Admin es obligatorio.") @Size(max = 100) String adminNombre,
            @NotBlank(message = "El apellido del Admin es obligatorio.") @Size(max = 100) String adminApellido,
            @NotBlank(message = "El correo del Admin es obligatorio.") @Email(message = "El correo del Admin no es válido.")
            @Size(max = 150) String adminEmail,
            @NotBlank(message = "La contraseña inicial es obligatoria.")
            @Size(min = 8, max = 100, message = "La contraseña debe tener al menos 8 caracteres.") String adminPassword,
            @Size(max = 30) String adminTelefono,
            @NotBlank(message = "Escribe el motivo: queda en el historial.") @Size(max = 300) String motivo) {
    }

    public record EditarEmpresaRequest(
            @NotBlank(message = "La razón social es obligatoria.") @Size(max = 150) String razonSocial,
            @NotBlank(message = "El NIT es obligatorio.") @Size(max = 50) String nit,
            @Size(max = 50) String tipoRubro,
            @Size(max = 100) String ciudad,
            @Email(message = "El correo de la empresa no es válido.") @Size(max = 150) String correoContacto,
            @Size(max = 30) String telefono) {
    }

    /** Rol que se le puede asignar a una cuenta de esa empresa. */
    public record RolEmpresaResponse(Long id, String nombre, boolean propio) {
    }
}
