package bo.edu.uagrm.nexomrp.saas.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "cuestionario_onboarding")
public class CuestionarioOnboarding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cuestionario")
    private Long id;

    @Column(name = "id_empresa", nullable = false, unique = true)
    private Long idEmpresa;

    @Column(name = "rubro", nullable = false, length = 100)
    private String rubro;

    @Column(name = "dias_laborales", nullable = false)
    private int diasLaborales = 5;

    @Column(name = "turnos_trabajo", nullable = false)
    private int turnosTrabajo = 1;

    @Column(name = "horizonte_semanas", nullable = false)
    private int horizonteSemanas = 12;

    @Column(name = "tipo_manufactura", length = 50)
    private String tipoManufactura = "POR_LOTES";

    @Column(name = "tamano_personal", length = 50)
    private String tamanoPersonal;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant creadoEn;

    public CuestionarioOnboarding() {
    }

    public CuestionarioOnboarding(Long idEmpresa, String rubro, int diasLaborales, int turnosTrabajo,
            int horizonteSemanas, String tipoManufactura, String tamanoPersonal) {
        this.idEmpresa = idEmpresa;
        this.rubro = rubro != null && !rubro.isBlank() ? rubro.trim() : "MANUFACTURA";
        this.diasLaborales = diasLaborales > 0 ? diasLaborales : 5;
        this.turnosTrabajo = turnosTrabajo > 0 ? turnosTrabajo : 1;
        this.horizonteSemanas = horizonteSemanas > 0 ? horizonteSemanas : 12;
        this.tipoManufactura = tipoManufactura != null && !tipoManufactura.isBlank() ? tipoManufactura.trim() : "POR_LOTES";
        this.tamanoPersonal = tamanoPersonal;
    }

    @PrePersist
    public void prePersist() {
        if (this.creadoEn == null) {
            this.creadoEn = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getIdEmpresa() {
        return idEmpresa;
    }

    public void setIdEmpresa(Long idEmpresa) {
        this.idEmpresa = idEmpresa;
    }

    public String getRubro() {
        return rubro;
    }

    public void setRubro(String rubro) {
        this.rubro = rubro;
    }

    public int getDiasLaborales() {
        return diasLaborales;
    }

    public void setDiasLaborales(int diasLaborales) {
        this.diasLaborales = diasLaborales;
    }

    public int getTurnosTrabajo() {
        return turnosTrabajo;
    }

    public void setTurnosTrabajo(int turnosTrabajo) {
        this.turnosTrabajo = turnosTrabajo;
    }

    public int getHorizonteSemanas() {
        return horizonteSemanas;
    }

    public void setHorizonteSemanas(int horizonteSemanas) {
        this.horizonteSemanas = horizonteSemanas;
    }

    public String getTipoManufactura() {
        return tipoManufactura;
    }

    public void setTipoManufactura(String tipoManufactura) {
        this.tipoManufactura = tipoManufactura;
    }

    public String getTamanoPersonal() {
        return tamanoPersonal;
    }

    public void setTamanoPersonal(String tamanoPersonal) {
        this.tamanoPersonal = tamanoPersonal;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(Instant creadoEn) {
        this.creadoEn = creadoEn;
    }
}
