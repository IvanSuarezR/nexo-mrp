package bo.edu.uagrm.nexomrp.compras;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Proveedor de la empresa (HU-25). Mapea la tabla autoritativa {@code proveedor} de
 * {@code V11__sprint2_5_saas.sql} / {@code db2.5.txt}.
 *
 * <p>La razón social es el identificador funcional único por empresa
 * ({@code uq_proveedor_empresa_razon}); no existe columna de código.</p>
 */
@Entity
@Table(
    name = "proveedor",
    uniqueConstraints = @UniqueConstraint(name = "uq_proveedor_empresa_razon", columnNames = {"id_empresa", "razon_social"})
)
public class Proveedor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_proveedor")
    private Long id;

    @org.hibernate.annotations.TenantId
    @Column(name = "id_empresa", nullable = false, updatable = false)
    private Long empresaId;

    @Column(name = "razon_social", nullable = false, length = 150)
    private String razonSocial;

    @Column(name = "contacto", length = 100)
    private String contacto;

    @Column(name = "telefono", length = 50)
    private String telefono;

    @Column(name = "email", length = 150)
    private String email;

    @Column(name = "lead_time_dias", nullable = false)
    private Integer leadTimeDias = 1;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    public Proveedor() {
    }

    public Proveedor(String razonSocial) {
        this.razonSocial = razonSocial;
    }

    @PrePersist
    void onCreate() {
        if (empresaId == null) {
            Long tenantId = TenantContext.getTenantId();
            if (tenantId != null) {
                this.empresaId = tenantId;
            } else {
                var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.isAuthenticated()
                        && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)) {
                    throw new IllegalStateException("No se puede persistir Proveedor sin un contexto de tenant activo en una petición autenticada");
                }
                this.empresaId = TenantContext.DEFAULT_TENANT_ID;
            }
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getEmpresaId() {
        return empresaId;
    }

    public void setEmpresaId(Long empresaId) {
        this.empresaId = empresaId;
    }

    public String getRazonSocial() {
        return razonSocial;
    }

    public void setRazonSocial(String razonSocial) {
        this.razonSocial = razonSocial;
    }

    public String getContacto() {
        return contacto;
    }

    public void setContacto(String contacto) {
        this.contacto = contacto;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Integer getLeadTimeDias() {
        return leadTimeDias;
    }

    public void setLeadTimeDias(Integer leadTimeDias) {
        this.leadTimeDias = leadTimeDias;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }
}
