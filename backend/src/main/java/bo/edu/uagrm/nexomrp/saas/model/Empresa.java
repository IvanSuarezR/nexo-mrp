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
@Table(name = "empresa")
public class Empresa {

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

    @Column(name = "nit", length = 50, unique = true)
    private String nit;

    @Column(name = "correo_contacto", length = 150)
    private String correoContacto;

    @Column(name = "telefono", length = 30)
    private String telefono;

    @Column(name = "ciudad", length = 100)
    private String ciudad;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "creado_en")
    private Instant creadoEn;

    public Empresa() {
    }

    public Empresa(String codigoEmpresa, String razonSocial, String dominioSlug, String tipoRubro, String nit) {
        this.codigoEmpresa = codigoEmpresa;
        this.razonSocial = razonSocial;
        this.dominioSlug = dominioSlug;
        this.tipoRubro = tipoRubro != null ? tipoRubro : "MANUFACTURA";
        this.nit = nit;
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

    public String getNit() {
        return nit;
    }

    public void setNit(String nit) {
        this.nit = nit;
    }

    public String getCorreoContacto() {
        return correoContacto;
    }

    public void setCorreoContacto(String correoContacto) {
        this.correoContacto = correoContacto;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public String getCiudad() {
        return ciudad;
    }

    public void setCiudad(String ciudad) {
        this.ciudad = ciudad;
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
