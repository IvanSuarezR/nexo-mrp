package bo.edu.uagrm.nexomrp.catalog;

import java.math.BigDecimal;

import bo.edu.uagrm.nexomrp.empresa.Empresa;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "parametro_planificacion")
public class ParametroPlanificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_parametro")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_empresa", nullable = false)
    private Empresa empresa;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articulo", nullable = false, unique = true)
    private Articulo articulo;

    @Column(name = "periodos_poq", nullable = false)
    private Integer periodosPoq = 2;

    @Column(name = "stock_seguridad", nullable = false, precision = 14, scale = 4)
    private BigDecimal stockSeguridad = BigDecimal.ZERO;

    @Column(name = "punto_reorden", nullable = false, precision = 14, scale = 4)
    private BigDecimal puntoReorden = BigDecimal.ZERO;

    @Column(name = "lote_minimo", nullable = false, precision = 14, scale = 4)
    private BigDecimal loteMinimo = BigDecimal.ONE;

    @Column(name = "lote_multiplo", nullable = false, precision = 14, scale = 4)
    private BigDecimal loteMultiplo = BigDecimal.ONE;

    @Enumerated(EnumType.STRING)
    @Column(name = "politica_lote", nullable = false, length = 30)
    private PoliticaLote politicaLote = PoliticaLote.LOTE_A_LOTE;

    @PrePersist
    void onCreate() {
        if (empresa == null) {
            empresa = Empresa.defaultEmpresa();
        }
    }

    public ParametroPlanificacion() {
    }

    public ParametroPlanificacion(Articulo articulo) {
        this.articulo = articulo;
        this.empresa = Empresa.defaultEmpresa();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Empresa getEmpresa() {
        return empresa;
    }

    public void setEmpresa(Empresa empresa) {
        this.empresa = empresa;
    }

    public Long getIdEmpresa() {
        return empresa != null ? empresa.getId() : null;
    }

    public void setIdEmpresa(Long idEmpresa) {
        if (idEmpresa != null) {
            if (this.empresa == null) {
                this.empresa = new Empresa();
            }
            this.empresa.setId(idEmpresa);
        } else {
            this.empresa = null;
        }
    }

    public Articulo getArticulo() {
        return articulo;
    }

    public void setArticulo(Articulo articulo) {
        this.articulo = articulo;
    }

    public Integer getPeriodosPoq() {
        return periodosPoq;
    }

    public void setPeriodosPoq(Integer periodosPoq) {
        this.periodosPoq = (periodosPoq != null && periodosPoq > 0) ? periodosPoq : 2;
    }

    public BigDecimal getStockSeguridad() {
        return stockSeguridad;
    }

    public void setStockSeguridad(BigDecimal stockSeguridad) {
        this.stockSeguridad = stockSeguridad;
    }

    public BigDecimal getPuntoReorden() {
        return puntoReorden;
    }

    public void setPuntoReorden(BigDecimal puntoReorden) {
        this.puntoReorden = puntoReorden;
    }

    public BigDecimal getLoteMinimo() {
        return loteMinimo;
    }

    public void setLoteMinimo(BigDecimal loteMinimo) {
        this.loteMinimo = loteMinimo;
    }

    public BigDecimal getLoteMultiplo() {
        return loteMultiplo;
    }

    public void setLoteMultiplo(BigDecimal loteMultiplo) {
        this.loteMultiplo = loteMultiplo;
    }

    public PoliticaLote getPoliticaLote() {
        return politicaLote;
    }

    public void setPoliticaLote(PoliticaLote politicaLote) {
        this.politicaLote = politicaLote;
    }
}
