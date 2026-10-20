package bo.edu.uagrm.nexomrp.settings;

import java.time.LocalDate;

import bo.edu.uagrm.nexomrp.config.tenant.TenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
    name = "calendario_fabrica",
    uniqueConstraints = @UniqueConstraint(name = "uq_calendario_empresa_fecha", columnNames = { "id_empresa", "fecha" })
)
public class CalendarioFabrica extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_calendario")
    private Long id;

    @Column(name = "fecha", nullable = false)
    private LocalDate fecha;

    @Column(name = "es_laborable", nullable = false)
    private boolean esLaborable = true;

    @Column(name = "motivo_no_laborable", length = 150)
    private String motivoNoLaborable;

    public CalendarioFabrica() {
    }

    public CalendarioFabrica(LocalDate fecha, boolean esLaborable, String motivoNoLaborable) {
        this.fecha = fecha;
        this.esLaborable = esLaborable;
        this.motivoNoLaborable = motivoNoLaborable;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public void setFecha(LocalDate fecha) {
        this.fecha = fecha;
    }

    public boolean isEsLaborable() {
        return esLaborable;
    }

    public void setEsLaborable(boolean esLaborable) {
        this.esLaborable = esLaborable;
    }

    public String getMotivoNoLaborable() {
        return motivoNoLaborable;
    }

    public void setMotivoNoLaborable(String motivoNoLaborable) {
        this.motivoNoLaborable = motivoNoLaborable;
    }
}
