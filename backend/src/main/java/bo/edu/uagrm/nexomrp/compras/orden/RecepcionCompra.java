package bo.edu.uagrm.nexomrp.compras.orden;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import bo.edu.uagrm.nexomrp.config.tenant.TenantEntity;
import bo.edu.uagrm.nexomrp.inventory.Almacen;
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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/** Una entrega del proveedor (HU-27): total o parcial, a un almacén y en una fecha. */
@Entity
@Table(name = "recepcion_compra")
public class RecepcionCompra extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_recepcion")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_orden_compra", nullable = false)
    private OrdenCompra orden;

    @Column(name = "codigo", nullable = false, length = 30)
    private String codigo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_almacen", nullable = false)
    private Almacen almacen;

    @Column(name = "fecha", nullable = false)
    private LocalDate fecha;

    @Column(name = "recibido_por", length = 150)
    private String recibidoPor;

    @Column(name = "observaciones", length = 500)
    private String observaciones;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @OneToMany(mappedBy = "recepcion", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Linea> lineas = new ArrayList<>();

    protected RecepcionCompra() {
    }

    public RecepcionCompra(OrdenCompra orden, String codigo, Almacen almacen, LocalDate fecha, String recibidoPor,
            String observaciones) {
        this.orden = orden;
        this.codigo = codigo;
        this.almacen = almacen;
        this.fecha = fecha;
        this.recibidoPor = recibidoPor;
        this.observaciones = observaciones;
    }

    @PrePersist
    void alCrear() {
        creadoEn = Instant.now();
    }

    public void agregar(OrdenCompraLinea lineaOrden, BigDecimal cantidad, String lote, LocalDate vencimiento) {
        lineas.add(new Linea(this, lineaOrden, cantidad, lote, vencimiento));
    }

    public Long getId() { return id; }
    public OrdenCompra getOrden() { return orden; }
    public String getCodigo() { return codigo; }
    public Almacen getAlmacen() { return almacen; }
    public LocalDate getFecha() { return fecha; }
    public String getRecibidoPor() { return recibidoPor; }
    public String getObservaciones() { return observaciones; }
    public Instant getCreadoEn() { return creadoEn; }
    public List<Linea> getLineas() { return lineas; }

    @Entity
    @Table(name = "recepcion_compra_linea")
    public static class Linea extends TenantEntity {

        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        @Column(name = "id_recepcion_linea")
        private Long id;

        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "id_recepcion", nullable = false)
        private RecepcionCompra recepcion;

        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "id_linea", nullable = false)
        private OrdenCompraLinea lineaOrden;

        @Column(name = "cantidad", nullable = false, precision = 14, scale = 4)
        private BigDecimal cantidad;

        @Column(name = "lote", length = 60)
        private String lote;

        @Column(name = "fecha_vencimiento")
        private LocalDate fechaVencimiento;

        protected Linea() {
        }

        Linea(RecepcionCompra recepcion, OrdenCompraLinea lineaOrden, BigDecimal cantidad, String lote,
                LocalDate fechaVencimiento) {
            this.recepcion = recepcion;
            this.lineaOrden = lineaOrden;
            this.cantidad = cantidad;
            this.lote = lote;
            this.fechaVencimiento = fechaVencimiento;
        }

        public Long getId() { return id; }
        public OrdenCompraLinea getLineaOrden() { return lineaOrden; }
        public BigDecimal getCantidad() { return cantidad; }
        public String getLote() { return lote; }
        public LocalDate getFechaVencimiento() { return fechaVencimiento; }
    }
}
