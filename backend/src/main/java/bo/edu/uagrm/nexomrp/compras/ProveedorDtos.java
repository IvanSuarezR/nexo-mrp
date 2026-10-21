package bo.edu.uagrm.nexomrp.compras;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * DTOs de la gestión de proveedores (HU-25).
 *
 * <p>Los proveedores y sus artículos suministrados mapean las tablas autoritativas
 * {@code proveedor} y {@code articulo_proveedor} de {@code V14__sprint2_5_saas.sql} /
 * {@code db2.5.txt}. El identificador funcional del proveedor es la razón social
 * ({@code uq_proveedor_empresa_razon}); no hay columna de código.</p>
 */
public final class ProveedorDtos {

    private ProveedorDtos() {
    }

    /** Cuerpo para crear (POST) y editar (PUT) un proveedor. */
    public record ProveedorRequest(
        @NotBlank(message = "La razón social es obligatoria")
        @Size(max = 150, message = "La razón social admite hasta 150 caracteres")
        String razonSocial,
        @Size(max = 100, message = "El contacto admite hasta 100 caracteres")
        String contacto,
        @Size(max = 50, message = "El teléfono admite hasta 50 caracteres")
        String telefono,
        @Email(message = "El email no tiene un formato válido")
        @Size(max = 150, message = "El email admite hasta 150 caracteres")
        String email,
        @Min(value = 0, message = "El lead time no puede ser negativo")
        Integer leadTimeDias
    ) {
    }

    public record ProveedorResponse(
        Long id,
        String razonSocial,
        String contacto,
        String telefono,
        String email,
        Integer leadTimeDias,
        boolean activo
    ) {
        public static ProveedorResponse from(Proveedor p) {
            return new ProveedorResponse(
                p.getId(),
                p.getRazonSocial(),
                p.getContacto(),
                p.getTelefono(),
                p.getEmail(),
                p.getLeadTimeDias(),
                p.isActivo()
            );
        }
    }

    /** Asociación de un artículo al proveedor con su precio y tiempo de entrega. */
    public record ArticuloProveedorRequest(
        @NotNull(message = "El artículo es obligatorio") Long idArticulo,
        @PositiveOrZero(message = "El precio unitario no puede ser negativo")
        @Digits(integer = 10, fraction = 4, message = "El precio admite hasta 4 decimales")
        BigDecimal precioUnitario,
        @NotNull(message = "El tiempo de entrega es obligatorio")
        @Min(value = 0, message = "El tiempo de entrega no puede ser negativo")
        Integer tiempoEntregaDias,
        Boolean esPredeterminado
    ) {
    }

    /** Edición de una asociación ya existente (el artículo no cambia). */
    public record ArticuloProveedorUpdateRequest(
        @PositiveOrZero(message = "El precio unitario no puede ser negativo")
        @Digits(integer = 10, fraction = 4, message = "El precio admite hasta 4 decimales")
        BigDecimal precioUnitario,
        @Min(value = 0, message = "El tiempo de entrega no puede ser negativo")
        Integer tiempoEntregaDias,
        Boolean esPredeterminado
    ) {
    }

    public record ArticuloProveedorResponse(
        Long id,
        Long idArticulo,
        String codigoArticulo,
        String descripcionArticulo,
        String unidadMedida,
        BigDecimal precioUnitario,
        Integer tiempoEntregaDias,
        boolean esPredeterminado
    ) {
        public static ArticuloProveedorResponse from(ArticuloProveedor ap) {
            return new ArticuloProveedorResponse(
                ap.getId(),
                ap.getArticulo().getId(),
                ap.getArticulo().getCodigo(),
                ap.getArticulo().getDescripcion(),
                ap.getArticulo().getUnidadMedida() != null
                    ? ap.getArticulo().getUnidadMedida().getSimbolo() : null,
                ap.getPrecioUnitario(),
                ap.getTiempoEntregaDias(),
                ap.isEsPredeterminado()
            );
        }
    }
}
