package bo.edu.uagrm.nexomrp.saas.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "configuracion_ui_empresa")
public class ConfiguracionUiEmpresa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_config_ui")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_empresa", nullable = false, unique = true)
    private Empresa empresa;

    @Column(name = "color_primario", nullable = false, length = 10)
    private String colorPrimario = "#1E40AF";

    @Column(name = "color_secundario", nullable = false, length = 10)
    private String colorSecundario = "#3B82F6";

    @Column(name = "logo_url", length = 255)
    private String logoUrl;

    @Column(name = "idioma_defecto", nullable = false, length = 5)
    private String idiomaDefecto = "es";

    @Column(name = "voz_agente", nullable = false, length = 50)
    private String vozAgente = "es-BO-Standard-A";

    public ConfiguracionUiEmpresa() {
    }

    public ConfiguracionUiEmpresa(Empresa empresa) {
        this.empresa = empresa;
    }

    public ConfiguracionUiEmpresa(Empresa empresa, String colorPrimario, String colorSecundario, String logoUrl,
            String idiomaDefecto, String vozAgente) {
        this.empresa = empresa;
        this.colorPrimario = colorPrimario != null ? colorPrimario : "#1E40AF";
        this.colorSecundario = colorSecundario != null ? colorSecundario : "#3B82F6";
        this.logoUrl = logoUrl;
        this.idiomaDefecto = idiomaDefecto != null ? idiomaDefecto : "es";
        this.vozAgente = vozAgente != null ? vozAgente : "es-BO-Standard-A";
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

    public String getColorPrimario() {
        return colorPrimario;
    }

    public void setColorPrimario(String colorPrimario) {
        this.colorPrimario = colorPrimario;
    }

    public String getColorSecundario() {
        return colorSecundario;
    }

    public void setColorSecundario(String colorSecundario) {
        this.colorSecundario = colorSecundario;
    }

    public String getLogoUrl() {
        return logoUrl;
    }

    public void setLogoUrl(String logoUrl) {
        this.logoUrl = logoUrl;
    }

    public String getIdiomaDefecto() {
        return idiomaDefecto;
    }

    public void setIdiomaDefecto(String idiomaDefecto) {
        this.idiomaDefecto = idiomaDefecto;
    }

    public String getVozAgente() {
        return vozAgente;
    }

    public void setVozAgente(String vozAgente) {
        this.vozAgente = vozAgente;
    }
}
