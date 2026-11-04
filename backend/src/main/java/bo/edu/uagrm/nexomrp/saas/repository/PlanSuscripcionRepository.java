package bo.edu.uagrm.nexomrp.saas.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import bo.edu.uagrm.nexomrp.saas.model.PlanSuscripcion;

@Repository
public interface PlanSuscripcionRepository extends JpaRepository<PlanSuscripcion, Long> {

    Optional<PlanSuscripcion> findByNombreIgnoreCase(String nombre);

    List<PlanSuscripcion> findAllByOrderByPrecioMensualAsc();

    List<PlanSuscripcion> findByActivoTrueOrderByPrecioMensualAsc();
}
