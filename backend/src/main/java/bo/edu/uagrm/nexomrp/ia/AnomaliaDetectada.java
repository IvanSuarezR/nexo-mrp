package bo.edu.uagrm.nexomrp.ia;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import bo.edu.uagrm.nexomrp.config.tenant.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/** HU-36: un consumo semanal o un plazo de proveedor fuera de lo normal. {@code clave} evita repetirla. */
@Entity
@Table(name = "anomalia_detectada")
public class AnomaliaDetectada extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_anomalia")
    private Long id;

    @Column(name = "tipo", nullable = false, length = 30)
    private String tipo;
    @Column(name = "clave", nullable = false, length = 120)
    private String clave;
    @Column(name = "id_articulo")
    private Long articuloId;
    @Column(name = "id_proveedor")
    private Long proveedorId;
    @Column(name = "periodo", nullable = false)
    private LocalDate periodo;
    @Column(name = "valor", nullable = false, precision = 14, scale = 4)
    private BigDecimal valor;
    @Column(name = "esperado", nullable = false, precision = 14, scale = 4)
    private BigDecimal esperado;
    @Column(name = "puntaje", nullable = false, precision = 8, scale = 2)
    private BigDecimal puntaje;
    @Column(name = "descripcion", nullable = false, length = 500)
    private String descripcion;
    @Column(name = "motor", nullable = false, length = 60)
    private String motor;
    @Column(name = "revisada", nullable = false)
    private boolean revisada;
    @Column(name = "detectada_en", nullable = false)
    private Instant detectadaEn;

    protected AnomaliaDetectada() {
    }

    public AnomaliaDetectada(String tipo, String clave, Long articuloId, Long proveedorId, LocalDate periodo,
            BigDecimal valor, BigDecimal esperado, BigDecimal puntaje, String descripcion, String motor) {
        this.tipo = tipo;
        this.clave = clave;
        this.articuloId = articuloId;
        this.proveedorId = proveedorId;
        this.periodo = periodo;
        this.valor = valor;
        this.esperado = esperado;
        this.puntaje = puntaje;
        this.descripcion = descripcion.length() > 500 ? descripcion.substring(0, 500) : descripcion;
        this.motor = motor;
    }

    @PrePersist
    void alCrear() {
        detectadaEn = Instant.now();
    }

    public void marcarRevisada() {
        revisada = true;
    }

    public Long getId() { return id; }
    public String getTipo() { return tipo; }
    public String getClave() { return clave; }
    public Long getArticuloId() { return articuloId; }
    public Long getProveedorId() { return proveedorId; }
    public LocalDate getPeriodo() { return periodo; }
    public BigDecimal getValor() { return valor; }
    public BigDecimal getEsperado() { return esperado; }
    public BigDecimal getPuntaje() { return puntaje; }
    public String getDescripcion() { return descripcion; }
    public String getMotor() { return motor; }
    public boolean isRevisada() { return revisada; }
    public Instant getDetectadaEn() { return detectadaEn; }
}
