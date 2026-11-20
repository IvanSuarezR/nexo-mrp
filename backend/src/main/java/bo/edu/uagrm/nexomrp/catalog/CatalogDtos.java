package bo.edu.uagrm.nexomrp.catalog;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class CatalogDtos {

    private CatalogDtos() {
    }

    public record ArticuloResponse(
        Long id,
        Long idUnidad,
        String nombreUnidad,
        String simboloUnidad,
        String codigo,
        String descripcion,
        TipoArticulo tipo,
        OrigenArticulo origen,
        Integer leadTime,
        ClasificacionAbc clasificacionAbc,
        Integer lowLevelCode,
        boolean activo,
        BigDecimal consumoAnual,
        boolean abcManual,
        Instant creadoEn,
        boolean controlaLote
    ) {
        public static ArticuloResponse from(Articulo a) {
            return new ArticuloResponse(
                a.getId(),
                a.getUnidadMedida() != null ? a.getUnidadMedida().getId() : null,
                a.getUnidadMedida() != null ? a.getUnidadMedida().getNombre() : null,
                a.getUnidadMedida() != null ? a.getUnidadMedida().getSimbolo() : null,
                a.getCodigo(),
                a.getDescripcion(),
                a.getTipo(),
                a.getOrigen(),
                a.getLeadTime(),
                a.getClasificacionAbc(),
                a.getLowLevelCode(),
                a.isActivo(),
                a.getConsumoAnual(),
                a.isAbcManual(),
                a.getCreadoEn(),
                a.isControlaLote()
            );
        }
    }

    public record CreateArticuloRequest(
        @NotNull Long idUnidad,
        @NotBlank @Size(max = 50) String codigo,
        @NotBlank @Size(max = 255) String descripcion,
        @NotNull TipoArticulo tipo,
        OrigenArticulo origen,
        @NotNull @Min(0) Integer leadTime,
        @DecimalMin("0.0") BigDecimal consumoAnual,
        Boolean controlaLote
    ) {
        /** Compatibilidad con quien no envía el control de lotes (HU-14): queda sin lotes. */
        public CreateArticuloRequest(Long idUnidad, String codigo, String descripcion, TipoArticulo tipo,
                OrigenArticulo origen, Integer leadTime, BigDecimal consumoAnual) {
            this(idUnidad, codigo, descripcion, tipo, origen, leadTime, consumoAnual, null);
        }
    }

    public record UpdateArticuloRequest(
        @NotNull Long idUnidad,
        @NotBlank @Size(max = 50) String codigo,
        @NotBlank @Size(max = 255) String descripcion,
        @NotNull TipoArticulo tipo,
        OrigenArticulo origen,
        @NotNull @Min(0) Integer leadTime,
        Boolean activo,
        @DecimalMin("0.0") BigDecimal consumoAnual,
        Boolean controlaLote
    ) {
        public UpdateArticuloRequest(Long idUnidad, String codigo, String descripcion, TipoArticulo tipo,
                OrigenArticulo origen, Integer leadTime, Boolean activo, BigDecimal consumoAnual) {
            this(idUnidad, codigo, descripcion, tipo, origen, leadTime, activo, consumoAnual, null);
        }
    }

    public record UpdateClaseAbcRequest(
        @NotNull ClasificacionAbc clase
    ) {
    }

    public record ParametroPlanificacionResponse(
        Long id,
        Long idArticulo,
        String codigoArticulo,
        String descripcionArticulo,
        BigDecimal stockSeguridad,
        BigDecimal puntoReorden,
        BigDecimal loteMinimo,
        BigDecimal loteMultiplo,
        PoliticaLote politicaLote,
        Integer periodosPoq
    ) {
        public static ParametroPlanificacionResponse from(ParametroPlanificacion p) {
            return new ParametroPlanificacionResponse(
                p.getId(),
                p.getArticulo() != null ? p.getArticulo().getId() : null,
                p.getArticulo() != null ? p.getArticulo().getCodigo() : null,
                p.getArticulo() != null ? p.getArticulo().getDescripcion() : null,
                p.getStockSeguridad(),
                p.getPuntoReorden(),
                p.getLoteMinimo(),
                p.getLoteMultiplo(),
                p.getPoliticaLote(),
                p.getPeriodosPoq()
            );
        }
    }

    public record UpdateParametroPlanificacionRequest(
        @NotNull @DecimalMin("0.0") BigDecimal stockSeguridad,
        @NotNull @DecimalMin("0.0") BigDecimal puntoReorden,
        @NotNull @DecimalMin(value = "0.0001") BigDecimal loteMinimo,
        @NotNull @DecimalMin(value = "0.0001") BigDecimal loteMultiplo,
        @NotNull PoliticaLote politicaLote,
        @Min(1) Integer periodosPoq
    ) {
    }
}
