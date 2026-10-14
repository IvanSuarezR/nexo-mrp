package bo.edu.uagrm.nexomrp.mrp;

import java.math.BigDecimal;
import java.time.LocalDate;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.empresa.Empresa;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "orden_planificada_mrp")
public class OrdenPlanificadaMrp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_orden_planificada")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_corrida", nullable = false)
    private MrpCorrida corrida;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_empresa", nullable = false)
    private Empresa empresa;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articulo", nullable = false)
    private Articulo articulo;

    @Column(name = "tipo_orden", nullable = false, length = 20)
    private String tipoOrden;

    @Column(name = "cantidad", nullable = false, precision = 14, scale = 4)
    private BigDecimal cantidad;

    @Column(name = "fecha_requerida", nullable = false)
    private LocalDate fechaRequerida;

    @Column(name = "fecha_liberacion", nullable = false)
    private LocalDate fechaLiberacion;

    @Column(name = "semana_periodo", nullable = false)
    private Integer semanaPeriodo;

    @Column(name = "estado", nullable = false, length = 20)
    private String estado = "PLANIFICADA";

    public OrdenPlanificadaMrp() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public MrpCorrida getCorrida() {
        return corrida;
    }

    public void setCorrida(MrpCorrida corrida) {
        this.corrida = corrida;
    }

    public Empresa getEmpresa() {
        return empresa;
    }

    public void setEmpresa(Empresa empresa) {
        this.empresa = empresa;
    }

    public Articulo getArticulo() {
        return articulo;
    }

    public void setArticulo(Articulo articulo) {
        this.articulo = articulo;
    }

    public String getTipoOrden() {
        return tipoOrden;
    }

    public void setTipoOrden(String tipoOrden) {
        this.tipoOrden = tipoOrden;
    }

    public BigDecimal getCantidad() {
        return cantidad;
    }

    public void setCantidad(BigDecimal cantidad) {
        this.cantidad = cantidad;
    }

    public LocalDate getFechaRequerida() {
        return fechaRequerida;
    }

    public void setFechaRequerida(LocalDate fechaRequerida) {
        this.fechaRequerida = fechaRequerida;
    }

    public LocalDate getFechaLiberacion() {
        return fechaLiberacion;
    }

    public void setFechaLiberacion(LocalDate fechaLiberacion) {
        this.fechaLiberacion = fechaLiberacion;
    }

    public Integer getSemanaPeriodo() {
        return semanaPeriodo;
    }

    public void setSemanaPeriodo(Integer semanaPeriodo) {
        this.semanaPeriodo = semanaPeriodo;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }
}
