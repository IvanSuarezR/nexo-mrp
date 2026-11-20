package bo.edu.uagrm.nexomrp.bom;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public final class BomDtos {

    private BomDtos() {
    }

    public record BomDetalleResponse(
        Long id,
        Long idComponente,
        String codigoComponente,
        String descripcionComponente,
        String unidadMedidaComponente,
        BigDecimal cantidad,
        BigDecimal merma
    ) {
        public static BomDetalleResponse from(BomDetalle d) {
            return new BomDetalleResponse(
                d.getId(),
                d.getComponente() != null ? d.getComponente().getId() : null,
                d.getComponente() != null ? d.getComponente().getCodigo() : null,
                d.getComponente() != null ? d.getComponente().getDescripcion() : null,
                d.getComponente() != null && d.getComponente().getUnidadMedida() != null
                    ? d.getComponente().getUnidadMedida().getSimbolo() : null,
                d.getCantidad(),
                d.getMerma()
            );
        }
    }

    public record BomResponse(
        Long id,
        Long idArticulo,
        String codigoArticulo,
        String descripcionArticulo,
        LocalDate fecha,
        EstadoBom estado,
        List<BomDetalleResponse> componentes,
        Integer version,
        LocalDate vigenteDesde,
        LocalDate vigenteHasta,
        String notaVersion
    ) {
        public static BomResponse from(Bom b) {
            List<BomDetalleResponse> det = b.getComponentes() != null
                ? b.getComponentes().stream().map(BomDetalleResponse::from).toList()
                : List.of();
            return new BomResponse(
                b.getId(),
                b.getArticulo() != null ? b.getArticulo().getId() : null,
                b.getArticulo() != null ? b.getArticulo().getCodigo() : null,
                b.getArticulo() != null ? b.getArticulo().getDescripcion() : null,
                b.getFecha(),
                b.getEstado(),
                det,
                b.getVersion(),
                b.getVigenteDesde(),
                b.getVigenteHasta(),
                b.getNotaVersion()
            );
        }
    }

    public record BomDetalleRequest(
        @NotNull Long idComponente,
        @NotNull @DecimalMin(value = "0.0001") BigDecimal cantidad,
        @NotNull @DecimalMin("0.0") @DecimalMax("99.99") BigDecimal merma
    ) {
    }

    public record CreateBomRequest(
        @NotNull Long idArticulo,
        LocalDate fecha,
        EstadoBom estado,
        @NotEmpty List<BomDetalleRequest> componentes
    ) {
    }

    public record UpdateBomRequest(
        LocalDate fecha,
        EstadoBom estado,
        @NotEmpty List<BomDetalleRequest> componentes
    ) {
    }

    public record ExplosionNodoResponse(
        int nivel,
        Long idArticulo,
        String codigo,
        String descripcion,
        String unidadMedida,
        BigDecimal cantidadPorUnidad,
        BigDecimal merma,
        BigDecimal cantidadRequeridaAcumulada,
        Integer leadTime,
        Integer lowLevelCode,
        List<ExplosionNodoResponse> componentes
    ) {
    }

    public record ImplosionItemResponse(
        Long idBom,
        Long idArticuloPadre,
        String codigoPadre,
        String descripcionPadre,
        BigDecimal cantidadRequerida,
        BigDecimal merma,
        EstadoBom estadoBom
    ) {
    }

    /** Lista de materiales con la que se fabrica un artículo en una fecha (órdenes de producción). */
    public record EstructuraVigente(Long bomId, LocalDate vigenteDesde, List<ComponenteVigente> componentes) {
    }

    /**
     * @param cantidadPorUnidad cantidad del componente por cada unidad del padre, sin merma.
     * @param mermaPorcentaje   merma teórica en porcentaje (5 = 5 %).
     */
    public record ComponenteVigente(Long articuloId, String codigo, String descripcion, String unidad,
            java.math.BigDecimal cantidadPorUnidad, java.math.BigDecimal mermaPorcentaje) {
    }

    /** HU-09: nueva versión a partir de otra (copia sus componentes como borrador). */
    public record NuevaVersionRequest(@jakarta.validation.constraints.Size(max = 300) String nota) {
    }

    /** HU-09: activar una versión desde una fecha; si es futura, queda programada. */
    public record ActivarVersionRequest(LocalDate vigenteDesde) {
    }
}
