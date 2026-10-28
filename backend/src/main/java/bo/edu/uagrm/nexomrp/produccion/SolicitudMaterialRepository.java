package bo.edu.uagrm.nexomrp.produccion;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface SolicitudMaterialRepository extends JpaRepository<SolicitudMaterial, Long> {

    Page<SolicitudMaterial> findByEstadoInOrderByCreadaEnDesc(
            List<EstadoSolicitudMaterial> estados, Pageable pageable);

    Page<SolicitudMaterial> findAllByOrderByCreadaEnDesc(Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from SolicitudMaterial s where s.id = :id and s.idEmpresa = :empresaId")
    Optional<SolicitudMaterial> buscarParaEntrega(
            @Param("id") Long id, @Param("empresaId") Long empresaId);

    @Query("select distinct s from SolicitudMaterial s left join fetch s.articuloFabricar "
            + "left join fetch s.ordenPlanificada left join fetch s.detalles d "
            + "left join fetch d.articulo where s.id = :id and s.idEmpresa = :empresaId")
    Optional<SolicitudMaterial> buscarDetalle(
            @Param("id") Long id, @Param("empresaId") Long empresaId);
}
