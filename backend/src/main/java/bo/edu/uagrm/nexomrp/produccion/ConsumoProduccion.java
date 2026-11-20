package bo.edu.uagrm.nexomrp.produccion;

import java.math.BigDecimal;
import java.time.Instant;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.config.tenant.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Consumo de un componente en un cierre de producción (HU-33). {@code cantidadEstandar} es lo que pide la lista de
 * materiales sin merma; {@code cantidadTeorica}, con la merma de la BOM; {@code cantidadReal}, lo que salió.
 */
@Entity
@Table(name = "orden_produccion_consumo")
public class ConsumoProduccion extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_consumo")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_orden_produccion", nullable = false)
    private OrdenProduccion orden;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articulo", nullable = false)
    private Articulo articulo;

    @Column(name = "cantidad_producida", nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidadProducida;

    @Column(name = "cantidad_estandar", nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidadEstandar;

    @Column(name = "cantidad_teorica", nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidadTeorica;

    @Column(name = "cantidad_real", nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidadReal;

    @Column(name = "merma_teorica", nullable = false, precision = 7, scale = 2)
    private BigDecimal mermaTeorica = BigDecimal.ZERO;

    @Column(name = "registrado_por", length = 150)
    private String registradoPor;

    @Column(name = "fecha", nullable = false)
    private Instant fecha;

    protected ConsumoProduccion() {
    }

    public ConsumoProduccion(OrdenProduccion orden, Articulo articulo, BigDecimal cantidadProducida,
            BigDecimal cantidadEstandar, BigDecimal cantidadTeorica, BigDecimal cantidadReal,
            BigDecimal mermaTeorica, String registradoPor) {
        this.orden = orden;
        this.articulo = articulo;
        this.cantidadProducida = cantidadProducida;
        this.cantidadEstandar = cantidadEstandar;
        this.cantidadTeorica = cantidadTeorica;
        this.cantidadReal = cantidadReal;
        this.mermaTeorica = mermaTeorica;
        this.registradoPor = registradoPor;
    }

    @PrePersist
    void alCrear() {
        if (fecha == null) {
            fecha = Instant.now();
        }
    }

    public Long getId() { return id; }
    public OrdenProduccion getOrden() { return orden; }
    public Articulo getArticulo() { return articulo; }
    public BigDecimal getCantidadProducida() { return cantidadProducida; }
    public BigDecimal getCantidadEstandar() { return cantidadEstandar; }
    public BigDecimal getCantidadTeorica() { return cantidadTeorica; }
    public BigDecimal getCantidadReal() { return cantidadReal; }
    public BigDecimal getMermaTeorica() { return mermaTeorica; }
    public String getRegistradoPor() { return registradoPor; }
    public Instant getFecha() { return fecha; }
}
