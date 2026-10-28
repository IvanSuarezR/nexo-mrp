package bo.edu.uagrm.nexomrp.config.tenant;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;

/** Superclase de entidades aisladas por la columna id_empresa. */
@MappedSuperclass
public abstract class TenantEntity {

    @org.hibernate.annotations.TenantId
    @Column(name = "id_empresa", nullable = false, updatable = false)
    private Long idEmpresa;

    @PrePersist
    void asignarEmpresa() {
        if (idEmpresa == null) {
            idEmpresa = TenantContext.requireTenantId();
        }
    }

    public Long getIdEmpresa() {
        return idEmpresa;
    }

    public void setIdEmpresa(Long idEmpresa) {
        this.idEmpresa = idEmpresa;
    }
}
