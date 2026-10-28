package bo.edu.uagrm.nexomrp.respaldos;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Cada cuánto se respalda automáticamente una empresa (solo planes con respaldos automáticos). */
@Entity
@Table(name = "respaldo_programacion")
public class ProgramacionRespaldo {

    /** Las horas se interpretan en la zona de las empresas cliente. */
    public static final ZoneId ZONA = ZoneId.of("America/La_Paz");

    @Id
    @Column(name = "id_empresa")
    private Long idEmpresa;

    @Column(name = "activo", nullable = false)
    private boolean activo;

    /** DIARIA o SEMANAL (los lunes). */
    @Column(name = "frecuencia", nullable = false, length = 10)
    private String frecuencia = "DIARIA";

    @Column(name = "hora", nullable = false)
    private short hora = 2;

    /** Cantidad de respaldos automáticos que se conservan; los más antiguos se eliminan. */
    @Column(name = "retener", nullable = false)
    private short retener = 7;

    @Column(name = "ultimo_respaldo")
    private Instant ultimoRespaldo;

    @Column(name = "actualizado_por", length = 150)
    private String actualizadoPor;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn = Instant.now();

    protected ProgramacionRespaldo() {
    }

    ProgramacionRespaldo(Long idEmpresa) {
        this.idEmpresa = idEmpresa;
    }

    /** Si ya pasó la hora programada desde el último respaldo automático. */
    boolean tocaRespaldar(Instant ahora) {
        if (!activo) {
            return false;
        }
        ZonedDateTime local = ahora.atZone(ZONA);
        ZonedDateTime ultimaHoraProgramada = local.withHour(hora).withMinute(0).withSecond(0).withNano(0);
        if (ultimaHoraProgramada.isAfter(local)) {
            ultimaHoraProgramada = ultimaHoraProgramada.minusDays(1);
        }
        if ("SEMANAL".equals(frecuencia)) {
            while (ultimaHoraProgramada.getDayOfWeek() != DayOfWeek.MONDAY) {
                ultimaHoraProgramada = ultimaHoraProgramada.minusDays(1);
            }
        }
        return ultimoRespaldo == null || ultimoRespaldo.isBefore(ultimaHoraProgramada.toInstant());
    }

    void actualizar(boolean activo, String frecuencia, int hora, int retener, String usuario) {
        this.activo = activo;
        this.frecuencia = frecuencia;
        this.hora = (short) hora;
        this.retener = (short) retener;
        this.actualizadoPor = usuario;
        this.actualizadoEn = Instant.now();
    }

    void registrarRespaldo(Instant cuando) {
        this.ultimoRespaldo = cuando;
    }

    public Long getIdEmpresa() {
        return idEmpresa;
    }

    public boolean isActivo() {
        return activo;
    }

    public String getFrecuencia() {
        return frecuencia;
    }

    public int getHora() {
        return hora;
    }

    public int getRetener() {
        return retener;
    }

    public Instant getUltimoRespaldo() {
        return ultimoRespaldo;
    }
}
