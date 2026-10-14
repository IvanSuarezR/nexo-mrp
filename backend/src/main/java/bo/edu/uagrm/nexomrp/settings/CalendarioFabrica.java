package bo.edu.uagrm.nexomrp.settings;

import java.time.LocalDate;

import bo.edu.uagrm.nexomrp.empresa.Empresa;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "calendario_fabrica")
public class CalendarioFabrica {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_calendario")
    private Long id;

    @jakarta.persistence.ManyToOne(fetch = FetchType.LAZY, optional = false)
    @jakarta.persistence.JoinColumn(name = "id_empresa", nullable = false)
    private Empresa empresa;

    @jakarta.persistence.PrePersist
    void onCreate() {
        if (empresa == null) {
            empresa = Empresa.defaultEmpresa();
        }
    }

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

    public Empresa getEmpresa() {
        return empresa;
    }

    public void setEmpresa(Empresa empresa) {
        this.empresa = empresa;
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
