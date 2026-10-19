package bo.edu.uagrm.nexomrp.demand;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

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

/**
 * Pedido de un cliente con su fecha comprometida de entrega (HU-16).
 * El cliente se guarda como texto dentro del pedido: no existe un CRUD de clientes.
 */
@Entity
@Table(name = "pedido_cliente")
public class PedidoCliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pedido")
    private Long id;

    @Column(name = "cliente_nombre", nullable = false, length = 150)
    private String clienteNombre;

    @Column(name = "cliente_contacto", length = 150)
    private String clienteContacto;

    @Column(name = "fecha_registro", nullable = false)
    private LocalDate fechaRegistro;

    @Column(name = "fecha_comprometida", nullable = false)
    private LocalDate fechaComprometida;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoPedido estado = EstadoPedido.FIRME;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PedidoClienteDetalle> detalles = new ArrayList<>();

    public PedidoCliente() {
    }

    public PedidoCliente(String clienteNombre, String clienteContacto, LocalDate fechaComprometida) {
        this.clienteNombre = clienteNombre;
        this.clienteContacto = clienteContacto;
        this.fechaComprometida = fechaComprometida;
    }

    @PrePersist
    void onCreate() {
        if (fechaRegistro == null) {
            fechaRegistro = LocalDate.now();
        }
        if (creadoEn == null) {
            creadoEn = Instant.now();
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

    public String getClienteNombre() {
        return clienteNombre;
    }

    public void setClienteNombre(String clienteNombre) {
        this.clienteNombre = clienteNombre;
    }

    public String getClienteContacto() {
        return clienteContacto;
    }

    public void setClienteContacto(String clienteContacto) {
        this.clienteContacto = clienteContacto;
    }

    public LocalDate getFechaRegistro() {
        return fechaRegistro;
    }

    public void setFechaRegistro(LocalDate fechaRegistro) {
        this.fechaRegistro = fechaRegistro;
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

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(Instant creadoEn) {
        this.creadoEn = creadoEn;
    }

    public List<PedidoClienteDetalle> getDetalles() {
        return detalles;
    }

    public void setDetalles(List<PedidoClienteDetalle> detalles) {
        this.detalles = detalles;
    }
}
