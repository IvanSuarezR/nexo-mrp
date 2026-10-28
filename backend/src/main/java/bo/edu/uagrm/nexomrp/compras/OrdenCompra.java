package bo.edu.uagrm.nexomrp.compras;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import bo.edu.uagrm.nexomrp.config.tenant.TenantEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
    name = "orden_compra",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_orden_compra_empresa_codigo",
        columnNames = {"id_empresa", "codigo"}
    )
)
public class OrdenCompra extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_orden_compra")
    private Long id;

    @Column(name = "codigo", nullable = false, length = 50)
    private String codigo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_proveedor", nullable = false)
    private Proveedor proveedor;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoOrdenCompra estado = EstadoOrdenCompra.PENDIENTE;

    @Column(name = "creada_en", nullable = false, updatable = false)
    private Instant creadaEn;

    @OneToMany(mappedBy = "ordenCompra", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrdenCompraDetalle> detalles = new ArrayList<>();

    @PrePersist
    void marcarCreacion() {
        if (creadaEn == null) {
            creadaEn = Instant.now();
        }
    }

    public void agregarDetalle(OrdenCompraDetalle detalle) {
        detalles.add(detalle);
        detalle.setOrdenCompra(this);
    }

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public Proveedor getProveedor() { return proveedor; }
    public void setProveedor(Proveedor proveedor) { this.proveedor = proveedor; }
    public EstadoOrdenCompra getEstado() { return estado; }
    public void setEstado(EstadoOrdenCompra estado) { this.estado = estado; }
    public Instant getCreadaEn() { return creadaEn; }
    public List<OrdenCompraDetalle> getDetalles() { return detalles; }
}
