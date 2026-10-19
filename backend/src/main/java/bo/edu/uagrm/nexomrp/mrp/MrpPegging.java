package bo.edu.uagrm.nexomrp.mrp;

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
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "mrp_pegging")
public class MrpPegging {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pegging")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_orden_planificada", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private OrdenPlanificadaMrp ordenPlanificada;

    @Column(name = "id_pedido_origen")
    private Long pedidoOrigenId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_articulo_padre")
    private Articulo articuloPadre;

    @Column(name = "cantidad_asignada", nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidadAsignada;

    public MrpPegging() {
    }

    public MrpPegging(OrdenPlanificadaMrp ordenPlanificada, Long pedidoOrigenId, Articulo articuloPadre, BigDecimal cantidadAsignada) {
        this.ordenPlanificada = ordenPlanificada;
        this.pedidoOrigenId = pedidoOrigenId;
        this.articuloPadre = articuloPadre;
        this.cantidadAsignada = cantidadAsignada;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public OrdenPlanificadaMrp getOrdenPlanificada() {
        return ordenPlanificada;
    }

    public void setOrdenPlanificada(OrdenPlanificadaMrp ordenPlanificada) {
        this.ordenPlanificada = ordenPlanificada;
    }

    public Long getPedidoOrigenId() {
        return pedidoOrigenId;
    }

    public void setPedidoOrigenId(Long pedidoOrigenId) {
        this.pedidoOrigenId = pedidoOrigenId;
    }

    public Articulo getArticuloPadre() {
        return articuloPadre;
    }

    public void setArticuloPadre(Articulo articuloPadre) {
        this.articuloPadre = articuloPadre;
    }

    public BigDecimal getCantidadAsignada() {
        return cantidadAsignada;
    }

    public void setCantidadAsignada(BigDecimal cantidadAsignada) {
        this.cantidadAsignada = cantidadAsignada;
    }
}
