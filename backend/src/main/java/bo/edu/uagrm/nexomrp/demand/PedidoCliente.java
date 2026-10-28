package bo.edu.uagrm.nexomrp.demand;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import bo.edu.uagrm.nexomrp.config.tenant.TenantContext;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Pedido de un cliente con su fecha comprometida de entrega (HU-16).
 * El cliente se guarda como texto dentro del pedido: no existe un CRUD de clientes.
 *
 * <p>Esquema alineado con {@code pedido_cliente} de V14 ({@code db2.5.txt}): columnas
 * {@code codigo_pedido}, {@code cliente}, {@code fecha_emision}, {@code fecha_comprometida}
 * y {@code estado} (5 valores), más {@code id_empresa} para el aislamiento multi-tenant.
 */
@Entity
@Table(
    name = "pedido_cliente",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_pedido_empresa_codigo",
        columnNames = {"id_empresa", "codigo_pedido"}
    )
)
public class PedidoCliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pedido")
    private Long id;

    @org.hibernate.annotations.TenantId
    @Column(name = "id_empresa", nullable = false, updatable = false)
    private Long idEmpresa;

    @Column(name = "codigo_pedido", nullable = false, length = 50)
    private String codigoPedido;

    @Column(name = "cliente", nullable = false, length = 150)
    private String cliente;

    @Column(name = "fecha_emision", nullable = false)
    private LocalDate fechaEmision;

    @Column(name = "fecha_comprometida", nullable = false)
    private LocalDate fechaComprometida;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoPedido estado = EstadoPedido.CONFIRMADO;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PedidoClienteDetalle> detalles = new ArrayList<>();

    public PedidoCliente() {
    }

    public PedidoCliente(String codigoPedido, String cliente, LocalDate fechaComprometida) {
        this.codigoPedido = codigoPedido;
        this.cliente = cliente;
        this.fechaComprometida = fechaComprometida;
    }

    @PrePersist
    void onCreate() {
        if (fechaEmision == null) {
            fechaEmision = LocalDate.now();
        }
        if (idEmpresa == null) {
            Long tenantId = TenantContext.getTenantId();
            if (tenantId != null) {
                this.idEmpresa = tenantId;
            } else {
                var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.isAuthenticated()
                        && !(auth instanceof org.springframework.security.authentication.AnonymousAuthenticationToken)) {
                    throw new IllegalStateException("No se puede persistir PedidoCliente sin un contexto de tenant activo en una petición autenticada");
                }
                this.idEmpresa = TenantContext.requireTenantId();
            }
        }
    }

    public void addDetalle(PedidoClienteDetalle detalle) {
        detalles.add(detalle);
        detalle.setPedido(this);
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

    public String getCodigoPedido() {
        return codigoPedido;
    }

    public void setCodigoPedido(String codigoPedido) {
        this.codigoPedido = codigoPedido;
    }

    public String getCliente() {
        return cliente;
    }

    public void setCliente(String cliente) {
        this.cliente = cliente;
    }

    public LocalDate getFechaEmision() {
        return fechaEmision;
    }

    public void setFechaEmision(LocalDate fechaEmision) {
        this.fechaEmision = fechaEmision;
    }

    public LocalDate getFechaComprometida() {
        return fechaComprometida;
    }

    public void setFechaComprometida(LocalDate fechaComprometida) {
        this.fechaComprometida = fechaComprometida;
    }

    public EstadoPedido getEstado() {
        return estado;
    }

    public void setEstado(EstadoPedido estado) {
        this.estado = estado;
    }

    public List<PedidoClienteDetalle> getDetalles() {
        return detalles;
    }

    public void setDetalles(List<PedidoClienteDetalle> detalles) {
        this.detalles = detalles;
    }
}
