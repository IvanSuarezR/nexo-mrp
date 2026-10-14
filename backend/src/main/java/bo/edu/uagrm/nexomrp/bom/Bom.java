package bo.edu.uagrm.nexomrp.bom;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import bo.edu.uagrm.nexomrp.catalog.Articulo;
import bo.edu.uagrm.nexomrp.empresa.Empresa;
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
public class Bom {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_bom")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_empresa", nullable = false)
    private Empresa empresa;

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

    public Bom() {
    }

    public Bom(Articulo articulo) {
        this.articulo = articulo;
    }

    @PrePersist
    void onCreate() {
        if (empresa == null) {
            empresa = Empresa.defaultEmpresa();
        }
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

    public Empresa getEmpresa() {
        return empresa;
    }

    public void setEmpresa(Empresa empresa) {
        this.empresa = empresa;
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

    public List<BomDetalle> getComponentes() {
        return componentes;
    }

    public void setComponentes(List<BomDetalle> componentes) {
        this.componentes = componentes;
    }
}
