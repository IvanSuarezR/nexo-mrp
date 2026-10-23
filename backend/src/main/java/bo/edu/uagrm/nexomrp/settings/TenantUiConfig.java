package bo.edu.uagrm.nexomrp.settings;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import bo.edu.uagrm.nexomrp.empresa.Empresa;
import bo.edu.uagrm.nexomrp.security.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

@Entity
@Table(name = "tenant_ui_config")
public class TenantUiConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_config_ui")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_empresa", nullable = false, unique = true)
    private Empresa empresa;

    @Column(name = "color_primario", nullable = false, length = 7)
    private String colorPrimario = "#2563EB";

    @Column(name = "color_secundario", nullable = false, length = 7)
    private String colorSecundario = "#0F172A";

    @Column(name = "color_acento", nullable = false, length = 7)
    private String colorAcento = "#F59E0B";

    @Column(name = "modo_tema", nullable = false, length = 10)
    private String modoTema = "CLARO";

    @Column(name = "logo", columnDefinition = "bytea")
    private byte[] logo;

    @Column(name = "logo_mime_type", length = 20)
    private String logoMimeType;

    @Column(name = "idioma_defecto", nullable = false, length = 5)
    private String idiomaDefecto = "es";

    @Column(name = "posicion_menu", nullable = false, length = 10)
    private String posicionMenu = "LATERAL";

    @Column(name = "menu_colapsado", nullable = false)
    private boolean menuColapsado;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "items_menu", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> itemsMenu = new HashMap<>();

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actualizado_por")
    private Usuario actualizadoPor;

    @Column(name = "actualizado_ip", length = 45)
    private String actualizadoIp;

    @PrePersist
    void onCreate() {
        if (actualizadoEn == null) {
            actualizadoEn = Instant.now();
        }
    }

    @PreUpdate
    void onUpdate() {
        actualizadoEn = Instant.now();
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

    public String getColorAcento() {
        return colorAcento;
    }

    public void setColorAcento(String colorAcento) {
        this.colorAcento = colorAcento;
    }

    public String getModoTema() {
        return modoTema;
    }

    public void setModoTema(String modoTema) {
        this.modoTema = modoTema;
    }

    public byte[] getLogo() {
        return logo;
    }

    public void setLogo(byte[] logo) {
        this.logo = logo;
    }

    public String getLogoMimeType() {
        return logoMimeType;
    }

    public void setLogoMimeType(String logoMimeType) {
        this.logoMimeType = logoMimeType;
    }

    public String getIdiomaDefecto() {
        return idiomaDefecto;
    }

    public void setIdiomaDefecto(String idiomaDefecto) {
        this.idiomaDefecto = idiomaDefecto;
    }

    public String getPosicionMenu() {
        return posicionMenu;
    }

    public void setPosicionMenu(String posicionMenu) {
        this.posicionMenu = posicionMenu;
    }

    public boolean isMenuColapsado() {
        return menuColapsado;
    }

    public void setMenuColapsado(boolean menuColapsado) {
        this.menuColapsado = menuColapsado;
    }

    public Map<String, Object> getItemsMenu() {
        return itemsMenu;
    }

    public void setItemsMenu(Map<String, Object> itemsMenu) {
        this.itemsMenu = itemsMenu;
    }

    public Instant getActualizadoEn() {
        return actualizadoEn;
    }

    public Usuario getActualizadoPor() {
        return actualizadoPor;
    }

    public void setActualizadoPor(Usuario actualizadoPor) {
        this.actualizadoPor = actualizadoPor;
    }

    public String getActualizadoIp() {
        return actualizadoIp;
    }

    public void setActualizadoIp(String actualizadoIp) {
        this.actualizadoIp = actualizadoIp;
    }
}