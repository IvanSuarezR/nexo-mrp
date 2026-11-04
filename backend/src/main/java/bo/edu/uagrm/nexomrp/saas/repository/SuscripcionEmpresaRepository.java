package bo.edu.uagrm.nexomrp.saas.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import bo.edu.uagrm.nexomrp.saas.model.SuscripcionEmpresa;

@Repository
public interface SuscripcionEmpresaRepository extends JpaRepository<SuscripcionEmpresa, Long> {

    @Query("SELECT s FROM SuscripcionEmpresa s WHERE s.empresa.id = :empresaId AND s.estado = :estado ORDER BY s.fechaFin DESC NULLS FIRST, s.id DESC")
    List<SuscripcionEmpresa> findByEmpresaIdAndEstadoOrderByFechaFinDesc(@Param("empresaId") Long empresaId, @Param("estado") String estado);

    default Optional<SuscripcionEmpresa> findTopByEmpresaIdAndEstadoOrderByFechaFinDesc(Long empresaId, String estado) {
        List<SuscripcionEmpresa> list = findByEmpresaIdAndEstadoOrderByFechaFinDesc(empresaId, estado);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    @Query("SELECT s FROM SuscripcionEmpresa s WHERE s.empresa.id = :empresaId ORDER BY s.fechaFin DESC NULLS FIRST, s.id DESC")
    List<SuscripcionEmpresa> findByEmpresaIdOrderByFechaFinDesc(@Param("empresaId") Long empresaId);

    default Optional<SuscripcionEmpresa> findTopByEmpresaIdOrderByFechaFinDesc(Long empresaId) {
        List<SuscripcionEmpresa> list = findByEmpresaIdOrderByFechaFinDesc(empresaId);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    long countByPlanId(Long idPlan);

    Optional<SuscripcionEmpresa> findFirstByEmpresaIdOrderByIdDesc(Long empresaId);

    boolean existsByPaymentIntentId(String paymentIntentId);

    boolean existsByReferenciaPago(String referenciaPago);
}
