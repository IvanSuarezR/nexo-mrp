package bo.edu.uagrm.nexomrp.compras;

import java.math.BigDecimal;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Artículo suministrado por un proveedor, con su precio y tiempo de entrega (HU-25). Mapea la tabla
 * autoritativa {@code articulo_proveedor} de {@code V14__sprint2_5_saas.sql} / {@code db2.5.txt}.
 *
 * <p>La tabla no tiene {@code id_empresa}: el tenant se deduce del proveedor
 * ({@code proveedor.id_empresa}). El par {@code (id_articulo, id_proveedor)} es único
 * ({@code uq_articulo_proveedor}).</p>
 */
@Entity
@Table(name = "articulo_proveedor")
public class ArticuloProveedor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_articulo_proveedor")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articulo", nullable = false)
    private Articulo articulo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_proveedor", nullable = false)
    private Proveedor proveedor;

    @Column(name = "precio_unitario", nullable = false, precision = 14, scale = 4)
    private BigDecimal precioUnitario = BigDecimal.ZERO;

    @Column(name = "tiempo_entrega_dias", nullable = false)
    private Integer tiempoEntregaDias = 0;

    @Column(name = "es_predeterminado", nullable = false)
    private boolean esPredeterminado = false;

    public ArticuloProveedor() {
    }

    public ArticuloProveedor(Articulo articulo, Proveedor proveedor, BigDecimal precioUnitario, Integer tiempoEntregaDias) {
        this.articulo = articulo;
        this.proveedor = proveedor;
        this.precioUnitario = precioUnitario != null ? precioUnitario : BigDecimal.ZERO;
        this.tiempoEntregaDias = tiempoEntregaDias != null ? tiempoEntregaDias : 0;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Articulo getArticulo() {
        return articulo;
    }

    public void setArticulo(Articulo articulo) {
        this.articulo = articulo;
    }

    public Proveedor getProveedor() {
        return proveedor;
    }

    public void setProveedor(Proveedor proveedor) {
        this.proveedor = proveedor;
    }

    public BigDecimal getPrecioUnitario() {
        return precioUnitario;
    }

    public void setPrecioUnitario(BigDecimal precioUnitario) {
        this.precioUnitario = precioUnitario;
    }

    public Integer getTiempoEntregaDias() {
        return tiempoEntregaDias;
    }

    public void setTiempoEntregaDias(Integer tiempoEntregaDias) {
        this.tiempoEntregaDias = tiempoEntregaDias;
    }

    public boolean isEsPredeterminado() {
        return esPredeterminado;
    }

    public void setEsPredeterminado(boolean esPredeterminado) {
        this.esPredeterminado = esPredeterminado;
    }
}
