package bo.edu.uagrm.nexomrp.settings;

import java.time.Instant;

import bo.edu.uagrm.nexomrp.empresa.Empresa;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

@Entity
@Table(name = "parametro_sistema")
public class ParametroSistema {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_configuracion")
    private Long id;

    @jakarta.persistence.ManyToOne(fetch = FetchType.LAZY, optional = false)
    @jakarta.persistence.JoinColumn(name = "id_empresa", nullable = false)
    private Empresa empresa;

    @Column(name = "horizonte_semanas", nullable = false)
    private Integer horizonteSemanas = 12;

    @Column(name = "unidad_tiempo_defecto", nullable = false, length = 20)
    private String unidadTiempoDefecto = "SEMANA";

    @Column(name = "moneda", nullable = false, length = 10)
    private String moneda = "BOB";

    @Column(name = "creado_en")
    private Instant creadoEn;

    @Column(name = "actualizado_en")
    private Instant actualizadoEn;

    public ParametroSistema() {
    }

    public ParametroSistema(Integer horizonteSemanas, String unidadTiempoDefecto, String moneda) {
        this.horizonteSemanas = horizonteSemanas;
        this.unidadTiempoDefecto = unidadTiempoDefecto;
        this.moneda = moneda;
    }

    @PrePersist
    void onCreate() {
        if (empresa == null) {
            empresa = Empresa.defaultEmpresa();
        }
        Instant now = Instant.now();
        if (creadoEn == null) {
            creadoEn = now;
        }
        if (actualizadoEn == null) {
            actualizadoEn = now;
        }
    }

    @PreUpdate
    void onUpdate() {
        actualizadoEn = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Empresa getEmpresa() {
        return empresa;
    }

    public void setEmpresa(Empresa empresa) {
        this.empresa = empresa;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Integer getHorizonteSemanas() {
        return horizonteSemanas;
    }

    public void setHorizonteSemanas(Integer horizonteSemanas) {
        this.horizonteSemanas = horizonteSemanas;
    }

    public String getUnidadTiempoDefecto() {
        return unidadTiempoDefecto;
    }

    public void setUnidadTiempoDefecto(String unidadTiempoDefecto) {
        this.unidadTiempoDefecto = unidadTiempoDefecto;
    }

    public String getMoneda() {
        return moneda;
    }

    public void setMoneda(String moneda) {
        this.moneda = moneda;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(Instant creadoEn) {
        this.creadoEn = creadoEn;
    }

    public Instant getActualizadoEn() {
        return actualizadoEn;
    }

    public void setActualizadoEn(Instant actualizadoEn) {
        this.actualizadoEn = actualizadoEn;
    }
}
