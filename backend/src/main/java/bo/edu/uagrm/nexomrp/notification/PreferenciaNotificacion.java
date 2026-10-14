package bo.edu.uagrm.nexomrp.notification;

import bo.edu.uagrm.nexomrp.security.Usuario;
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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "preferencia_notificacion", uniqueConstraints =
        @UniqueConstraint(name = "uq_preferencia_usuario_tipo", columnNames = {"id_usuario", "tipo"}))
public class PreferenciaNotificacion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_preferencia")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 30)
    private TipoNotificacion tipo;

    @Column(name = "habilitada", nullable = false)
    private boolean habilitada = true;

    protected PreferenciaNotificacion() {
    }

    public PreferenciaNotificacion(Usuario usuario, TipoNotificacion tipo) {
        this.usuario = usuario;
        this.tipo = tipo;
    }

    public TipoNotificacion getTipo() { return tipo; }
    public boolean isHabilitada() { return habilitada; }
    public void setHabilitada(boolean habilitada) { this.habilitada = habilitada; }
}
