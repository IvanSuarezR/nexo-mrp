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

@Entity
@Table(name = "mrp_matriz_periodo")
public class MrpMatrizPeriodo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_matriz")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_corrida", nullable = false)
    private MrpCorrida corrida;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articulo", nullable = false)
    private Articulo articulo;

    @Column(name = "periodo_semana", nullable = false)
    private Integer periodoSemana;

    @Column(name = "anio", nullable = false)
    private Integer anio;

    @Column(name = "necesidades_brutas", nullable = false, precision = 14, scale = 4)
    private BigDecimal necesidadesBrutas = BigDecimal.ZERO;

    @Column(name = "recepciones_programadas", nullable = false, precision = 14, scale = 4)
    private BigDecimal recepcionesProgramadas = BigDecimal.ZERO;

    @Column(name = "inventario_proyectado", nullable = false, precision = 14, scale = 4)
    private BigDecimal inventarioProyectado = BigDecimal.ZERO;

    @Column(name = "necesidades_netas", nullable = false, precision = 14, scale = 4)
    private BigDecimal necesidadesNetas = BigDecimal.ZERO;

    @Column(name = "recepcion_ordenes_planificadas", nullable = false, precision = 14, scale = 4)
    private BigDecimal recepcionOrdenesPlanificadas = BigDecimal.ZERO;

    @Column(name = "liberacion_ordenes", nullable = false, precision = 14, scale = 4)
    private BigDecimal liberacionOrdenes = BigDecimal.ZERO;

    public MrpMatrizPeriodo() {
    }

    public MrpMatrizPeriodo(MrpCorrida corrida, Articulo articulo, Integer periodoSemana, Integer anio) {
        this.corrida = corrida;
        this.articulo = articulo;
        this.periodoSemana = periodoSemana;
        this.anio = anio;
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

    public Articulo getArticulo() {
        return articulo;
    }

    public void setArticulo(Articulo articulo) {
        this.articulo = articulo;
    }

    public Integer getPeriodoSemana() {
        return periodoSemana;
    }

    public void setPeriodoSemana(Integer periodoSemana) {
        this.periodoSemana = periodoSemana;
    }

    public Integer getAnio() {
        return anio;
    }

    public void setAnio(Integer anio) {
        this.anio = anio;
    }

    public BigDecimal getNecesidadesBrutas() {
        return necesidadesBrutas;
    }

    public void setNecesidadesBrutas(BigDecimal necesidadesBrutas) {
        this.necesidadesBrutas = necesidadesBrutas;
    }

    public BigDecimal getRecepcionesProgramadas() {
        return recepcionesProgramadas;
    }

    public void setRecepcionesProgramadas(BigDecimal recepcionesProgramadas) {
        this.recepcionesProgramadas = recepcionesProgramadas;
    }

    public BigDecimal getInventarioProyectado() {
        return inventarioProyectado;
    }

    public void setInventarioProyectado(BigDecimal inventarioProyectado) {
        this.inventarioProyectado = inventarioProyectado;
    }

    public BigDecimal getNecesidadesNetas() {
        return necesidadesNetas;
    }

    public void setNecesidadesNetas(BigDecimal necesidadesNetas) {
        this.necesidadesNetas = necesidadesNetas;
    }

    public BigDecimal getRecepcionOrdenesPlanificadas() {
        return recepcionOrdenesPlanificadas;
    }

    public void setRecepcionOrdenesPlanificadas(BigDecimal recepcionOrdenesPlanificadas) {
        this.recepcionOrdenesPlanificadas = recepcionOrdenesPlanificadas;
    }

    public BigDecimal getLiberacionOrdenes() {
        return liberacionOrdenes;
    }

    public void setLiberacionOrdenes(BigDecimal liberacionOrdenes) {
        this.liberacionOrdenes = liberacionOrdenes;
    }
}
