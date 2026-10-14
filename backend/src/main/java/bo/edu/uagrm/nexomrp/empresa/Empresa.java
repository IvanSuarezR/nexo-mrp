package bo.edu.uagrm.nexomrp.empresa;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "empresa")
public class Empresa {

    private static final Empresa DEFAULT_EMPRESA = new Empresa("DEFAULT", "Empresa Principal Demo", "demo");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_empresa")
    private Long id;

    @Column(name = "codigo_empresa", nullable = false, unique = true, length = 50)
    private String codigoEmpresa;

    @Column(name = "razon_social", nullable = false, length = 150)
    private String razonSocial;

    @Column(name = "dominio_slug", nullable = false, unique = true, length = 50)
    private String dominioSlug;

    @Column(name = "tipo_rubro", nullable = false, length = 50)
    private String tipoRubro = "MANUFACTURA";

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "creado_en")
    private Instant creadoEn;

    public Empresa() {
    }

    public Empresa(String codigoEmpresa, String razonSocial, String dominioSlug) {
        this.codigoEmpresa = codigoEmpresa;
        this.razonSocial = razonSocial;
        this.dominioSlug = dominioSlug;
    }

    public static Empresa defaultEmpresa() {
        return DEFAULT_EMPRESA;
    }

    @PostPersist
    void afterPersist() {
        if (this == DEFAULT_EMPRESA && this.id != null) {
            DEFAULT_EMPRESA.setId(this.id);
        }
    }

    @PrePersist
    void onCreate() {
        if (creadoEn == null) {
            creadoEn = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCodigoEmpresa() {
        return codigoEmpresa;
    }

    public void setCodigoEmpresa(String codigoEmpresa) {
        this.codigoEmpresa = codigoEmpresa;
    }

    public String getRazonSocial() {
        return razonSocial;
    }

    public void setRazonSocial(String razonSocial) {
        this.razonSocial = razonSocial;
    }

    public String getDominioSlug() {
        return dominioSlug;
    }

    public void setDominioSlug(String dominioSlug) {
        this.dominioSlug = dominioSlug;
    }

    public String getTipoRubro() {
        return tipoRubro;
    }

    public void setTipoRubro(String tipoRubro) {
        this.tipoRubro = tipoRubro;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(Instant creadoEn) {
        this.creadoEn = creadoEn;
    }
}
