package bo.edu.uagrm.nexomrp.bom;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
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

@Entity
@Table(name = "bom")
public class Bom extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_bom")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articulo", nullable = false)
    private Articulo articulo;

    @Column(name = "fecha", nullable = false)
    private LocalDate fecha;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoBom estado = EstadoBom.ACTIVO;

    @OneToMany(mappedBy = "bom", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BomDetalle> componentes = new ArrayList<>();

    /** HU-09: número de versión dentro del artículo (1, 2, 3…). */
    @Column(name = "version", nullable = false)
    private Integer version = 1;

    @Column(name = "vigente_desde")
    private LocalDate vigenteDesde;

    @Column(name = "vigente_hasta")
    private LocalDate vigenteHasta;

    @Column(name = "nota_version", length = 300)
    private String notaVersion;

    public Bom() {
    }

    public Bom(Articulo articulo) {
        this.articulo = articulo;
    }

    @PrePersist
    void onCreate() {
        if (fecha == null) {
            fecha = LocalDate.now();
        }
    }

    public void addComponente(BomDetalle detalle) {
        componentes.add(detalle);
        detalle.setBom(this);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Articulo getArticulo() {
        return articulo;
    }

    public void setArticulo(Articulo articulo) {
        this.articulo = articulo;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public void setFecha(LocalDate fecha) {
        this.fecha = fecha;
    }

    public EstadoBom getEstado() {
        return estado;
    }

    public void setEstado(EstadoBom estado) {
        this.estado = estado;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }

    public LocalDate getVigenteDesde() {
        return vigenteDesde;
    }

    public void setVigenteDesde(LocalDate vigenteDesde) {
        this.vigenteDesde = vigenteDesde;
    }

    public LocalDate getVigenteHasta() {
        return vigenteHasta;
    }

    public void setVigenteHasta(LocalDate vigenteHasta) {
        this.vigenteHasta = vigenteHasta;
    }

    public String getNotaVersion() {
        return notaVersion;
    }

    public void setNotaVersion(String notaVersion) {
        this.notaVersion = notaVersion;
    }

    /** Si rige en esa fecha: activa o programada, desde su inicio y hasta su fin. */
    public boolean rigeEl(LocalDate dia) {
        boolean vigente = estado == EstadoBom.ACTIVO || estado == EstadoBom.PROGRAMADA;
        LocalDate desde = vigenteDesde != null ? vigenteDesde : fecha;
        return vigente && (desde == null || !desde.isAfter(dia)) && (vigenteHasta == null || !vigenteHasta.isBefore(dia));
    }

    public List<BomDetalle> getComponentes() {
        return componentes;
    }

    public void setComponentes(List<BomDetalle> componentes) {
        this.componentes = componentes;
    }
}
