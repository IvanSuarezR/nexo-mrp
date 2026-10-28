package bo.edu.uagrm.nexomrp.compras;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import bo.edu.uagrm.nexomrp.config.tenant.TenantEntity;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
import bo.edu.uagrm.nexomrp.security.Usuario;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
    name = "recepcion_compra",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_recepcion_compra_idempotencia",
        columnNames = {"id_empresa", "id_orden_compra", "clave_idempotencia"}
    )
)
public class RecepcionCompra extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_recepcion_compra")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_orden_compra", nullable = false)
    private OrdenCompra ordenCompra;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_almacen", nullable = false)
    private Almacen almacen;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @Column(name = "clave_idempotencia", nullable = false, length = 80)
    private String claveIdempotencia;

    @Column(name = "recibida_en", nullable = false, updatable = false)
    private Instant recibidaEn = Instant.now();

    @OneToMany(mappedBy = "recepcion", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<RecepcionCompraDetalle> detalles = new ArrayList<>();

    public void agregarDetalle(RecepcionCompraDetalle detalle) {
        detalles.add(detalle);
        detalle.setRecepcion(this);
    }

    public Long getId() { return id; }
    public OrdenCompra getOrdenCompra() { return ordenCompra; }
    public void setOrdenCompra(OrdenCompra ordenCompra) { this.ordenCompra = ordenCompra; }
    public Almacen getAlmacen() { return almacen; }
    public void setAlmacen(Almacen almacen) { this.almacen = almacen; }
    public Usuario getUsuario() { return usuario; }
    public void setUsuario(Usuario usuario) { this.usuario = usuario; }
    public String getClaveIdempotencia() { return claveIdempotencia; }
    public void setClaveIdempotencia(String claveIdempotencia) { this.claveIdempotencia = claveIdempotencia; }
    public Instant getRecibidaEn() { return recibidaEn; }
    public List<RecepcionCompraDetalle> getDetalles() { return detalles; }
}
