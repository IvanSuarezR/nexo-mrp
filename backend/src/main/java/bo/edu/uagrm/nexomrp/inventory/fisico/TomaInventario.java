package bo.edu.uagrm.nexomrp.inventory.fisico;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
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

/** Toma de inventario físico de un almacén (HU-15). */
@Entity
@Table(name = "toma_inventario")
public class TomaInventario extends TenantEntity {

    public enum Estado { ABIERTA, APROBADA, ANULADA }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_toma")
    private Long id;

    @Column(name = "codigo", nullable = false, length = 30)
    private String codigo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_almacen", nullable = false)
    private Almacen almacen;

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private Estado estado = Estado.ABIERTA;

    @Column(name = "observaciones", length = 500)
    private String observaciones;

    @Column(name = "abierta_por", length = 150)
    private String abiertaPor;

    @Column(name = "aprobada_por", length = 150)
    private String aprobadaPor;

    @Column(name = "fecha_apertura", nullable = false)
    private Instant fechaApertura;

    @Column(name = "fecha_cierre")
    private Instant fechaCierre;

    @OneToMany(mappedBy = "toma", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Linea> lineas = new ArrayList<>();

    protected TomaInventario() {
    }

    public TomaInventario(String codigo, Almacen almacen, String abiertaPor, String observaciones) {
        this.codigo = codigo;
        this.almacen = almacen;
        this.abiertaPor = abiertaPor;
        this.observaciones = observaciones;
    }

    @PrePersist
    void alCrear() {
        if (fechaApertura == null) {
            fechaApertura = Instant.now();
        }
    }

    public Linea agregar(Articulo articulo, BigDecimal cantidadSistema) {
        Linea linea = new Linea(this, articulo, cantidadSistema);
        lineas.add(linea);
        return linea;
    }

    public void cerrar(Estado nuevo, String usuario) {
        estado = nuevo;
        aprobadaPor = usuario;
        fechaCierre = Instant.now();
    }

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public Almacen getAlmacen() { return almacen; }
    public Estado getEstado() { return estado; }
    public String getObservaciones() { return observaciones; }
    public String getAbiertaPor() { return abiertaPor; }
    public String getAprobadaPor() { return aprobadaPor; }
    public Instant getFechaApertura() { return fechaApertura; }
    public Instant getFechaCierre() { return fechaCierre; }
    public List<Linea> getLineas() { return lineas; }

    @Entity
    @Table(name = "toma_inventario_linea")
    public static class Linea extends TenantEntity {

        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        @Column(name = "id_linea")
        private Long id;

        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "id_toma", nullable = false)
        private TomaInventario toma;

        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "id_articulo", nullable = false)
        private Articulo articulo;

        @Column(name = "cantidad_sistema", nullable = false, precision = 14, scale = 4)
        private BigDecimal cantidadSistema;

        @Column(name = "cantidad_contada", precision = 14, scale = 4)
        private BigDecimal cantidadContada;

        @Column(name = "contado_por", length = 150)
        private String contadoPor;

        protected Linea() {
        }

        Linea(TomaInventario toma, Articulo articulo, BigDecimal cantidadSistema) {
            this.toma = toma;
            this.articulo = articulo;
            this.cantidadSistema = cantidadSistema;
        }

        public void contar(BigDecimal cantidad, String usuario) {
            this.cantidadContada = cantidad;
            this.contadoPor = usuario;
        }

        public Long getId() { return id; }
        public Articulo getArticulo() { return articulo; }
        public BigDecimal getCantidadSistema() { return cantidadSistema; }
        public BigDecimal getCantidadContada() { return cantidadContada; }
        public String getContadoPor() { return contadoPor; }
    }
}
