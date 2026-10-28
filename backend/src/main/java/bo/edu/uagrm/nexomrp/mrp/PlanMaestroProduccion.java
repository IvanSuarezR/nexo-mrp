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
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
    name = "plan_maestro_produccion",
    uniqueConstraints = @UniqueConstraint(name = "uq_mps_empresa_art_periodo", columnNames = {"id_empresa", "id_articulo", "semana_periodo", "anio"})
)
public class PlanMaestroProduccion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_mps")
    private Long id;

    @org.hibernate.annotations.TenantId
    @Column(name = "id_empresa", nullable = false)
    private Long empresaId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articulo", nullable = false)
    private Articulo articulo;

    @Column(name = "semana_periodo", nullable = false)
    private Integer semanaPeriodo;

    @Column(name = "anio", nullable = false)
    private Integer anio;

    @Column(name = "cantidad_pronosticada", nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidadPronosticada = BigDecimal.ZERO;

    @Column(name = "cantidad_pedidos_firmes", nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidadPedidosFirmes = BigDecimal.ZERO;

    @Column(name = "cantidad_mps_final", nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidadMpsFinal = BigDecimal.ZERO;

    @Column(name = "disponible_para_prometer", nullable = false, precision = 14, scale = 4)
    private BigDecimal disponibleParaPrometer = BigDecimal.ZERO;

    public PlanMaestroProduccion() {
    }

    public PlanMaestroProduccion(Long empresaId, Articulo articulo, Integer semanaPeriodo, Integer anio, BigDecimal cantidadMpsFinal) {
        this.empresaId = empresaId;
        this.articulo = articulo;
        this.semanaPeriodo = semanaPeriodo;
        this.anio = anio;
        this.cantidadMpsFinal = cantidadMpsFinal != null ? cantidadMpsFinal : BigDecimal.ZERO;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getEmpresaId() {
        return empresaId;
    }

    public void setEmpresaId(Long empresaId) {
        this.empresaId = empresaId;
    }

    public Articulo getArticulo() {
        return articulo;
    }

    public void setArticulo(Articulo articulo) {
        this.articulo = articulo;
    }

    public Integer getSemanaPeriodo() {
        return semanaPeriodo;
    }

    public void setSemanaPeriodo(Integer semanaPeriodo) {
        this.semanaPeriodo = semanaPeriodo;
    }

    public Integer getAnio() {
        return anio;
    }

    public void setAnio(Integer anio) {
        this.anio = anio;
    }

    public BigDecimal getCantidadPronosticada() {
        return cantidadPronosticada;
    }

    public void setCantidadPronosticada(BigDecimal cantidadPronosticada) {
        this.cantidadPronosticada = cantidadPronosticada;
    }

    public BigDecimal getCantidadPedidosFirmes() {
        return cantidadPedidosFirmes;
    }

    public void setCantidadPedidosFirmes(BigDecimal cantidadPedidosFirmes) {
        this.cantidadPedidosFirmes = cantidadPedidosFirmes;
    }

    public BigDecimal getCantidadMpsFinal() {
        return cantidadMpsFinal;
    }

    public void setCantidadMpsFinal(BigDecimal cantidadMpsFinal) {
        this.cantidadMpsFinal = cantidadMpsFinal;
    }

    public BigDecimal getDisponibleParaPrometer() {
        return disponibleParaPrometer;
    }

    public void setDisponibleParaPrometer(BigDecimal disponibleParaPrometer) {
        this.disponibleParaPrometer = disponibleParaPrometer;
    }
}
