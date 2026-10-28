package bo.edu.uagrm.nexomrp.produccion;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EntregaMaterialRepository extends JpaRepository<EntregaMaterial, Long> {

    @Query("select distinct e from EntregaMaterial e left join fetch e.almacen "
            + "left join fetch e.usuario left join fetch e.detalles d "
            + "left join fetch d.detalleSolicitud linea left join fetch linea.articulo "
            + "left join fetch d.movimiento where e.solicitud.id = :solicitudId "
            + "and e.idEmpresa = :empresaId order by e.entregadaEn")
    List<EntregaMaterial> listarHistorial(
            @Param("solicitudId") Long solicitudId, @Param("empresaId") Long empresaId);

    @Query("select distinct e from EntregaMaterial e left join fetch e.almacen "
            + "left join fetch e.usuario left join fetch e.detalles d "
            + "left join fetch d.detalleSolicitud linea left join fetch linea.articulo "
            + "left join fetch d.movimiento where e.solicitud.id = :solicitudId "
            + "and e.claveIdempotencia = :clave and e.idEmpresa = :empresaId")
    Optional<EntregaMaterial> buscarPorClave(
            @Param("solicitudId") Long solicitudId,
            @Param("clave") String clave,
            @Param("empresaId") Long empresaId);
}
