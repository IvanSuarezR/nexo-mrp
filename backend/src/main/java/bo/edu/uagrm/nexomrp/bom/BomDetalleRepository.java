package bo.edu.uagrm.nexomrp.bom;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BomDetalleRepository extends JpaRepository<BomDetalle, Long> {

    @Query("SELECT d FROM BomDetalle d JOIN FETCH d.componente c JOIN FETCH c.unidadMedida WHERE d.bom.id = :bomId")
    List<BomDetalle> findWithComponenteByBomId(@Param("bomId") Long bomId);

    @Query("SELECT d FROM BomDetalle d JOIN FETCH d.bom b JOIN FETCH b.articulo a JOIN FETCH a.unidadMedida WHERE d.componente.id = :componenteId")
    List<BomDetalle> findWhereComponenteIsUsed(@Param("componenteId") Long componenteId);
}
