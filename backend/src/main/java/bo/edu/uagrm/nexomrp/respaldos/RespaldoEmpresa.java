package bo.edu.uagrm.nexomrp.respaldos;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/** Respaldo generado para una empresa: dónde está el archivo, qué contiene y su suma SHA-256. */
@Entity
@Table(name = "backup_empresa_registro")
public class RespaldoEmpresa {

    public static final String MANUAL = "MANUAL";
    public static final String AUTOMATICO = "AUTOMATICO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_backup")
    private Long id;

    @Column(name = "id_empresa", nullable = false)
    private Long idEmpresa;

    @Column(name = "tipo", nullable = false, length = 20)
    private String tipo;

    /** Nombre del objeto dentro del bucket de respaldos. */
    @Column(name = "archivo_url", nullable = false, length = 255)
    private String archivo;

    @Column(name = "checksum_sha256", length = 64)
    private String checksum;

    @Column(name = "creado_en")
    private Instant creadoEn;

    @Column(name = "modulos", nullable = false, length = 200)
    private String modulos;

    @Column(name = "tamano_bytes", nullable = false)
    private long tamanoBytes;

    @Column(name = "registros", nullable = false)
    private int registros;

    @Column(name = "creado_por", length = 150)
    private String creadoPor;

    @Column(name = "estado", nullable = false, length = 20)
    private String estado = "COMPLETADO";

    protected RespaldoEmpresa() {
    }

    RespaldoEmpresa(Long idEmpresa, String tipo, String archivo, String checksum, String modulos,
            long tamanoBytes, int registros, String creadoPor) {
        this.idEmpresa = idEmpresa;
        this.tipo = tipo;
        this.archivo = archivo;
        this.checksum = checksum;
        this.modulos = modulos;
        this.tamanoBytes = tamanoBytes;
        this.registros = registros;
        this.creadoPor = creadoPor;
    }

    @PrePersist
    void antesDeGuardar() {
        if (creadoEn == null) {
            creadoEn = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Long getIdEmpresa() {
        return idEmpresa;
    }

    public String getTipo() {
        return tipo;
    }

    public String getArchivo() {
        return archivo;
    }

    public String getChecksum() {
        return checksum;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public String getModulos() {
        return modulos;
    }

    public long getTamanoBytes() {
        return tamanoBytes;
    }

    public int getRegistros() {
        return registros;
    }

    public String getCreadoPor() {
        return creadoPor;
    }

    public String getEstado() {
        return estado;
    }
}
