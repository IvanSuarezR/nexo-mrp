package bo.edu.uagrm.nexomrp.bom;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BomRepository extends JpaRepository<Bom, Long> {

    @Query("SELECT DISTINCT b FROM Bom b JOIN FETCH b.articulo a JOIN FETCH a.unidadMedida LEFT JOIN FETCH b.componentes c LEFT JOIN FETCH c.componente comp LEFT JOIN FETCH comp.unidadMedida WHERE b.id = :id")
    Optional<Bom> findWithDetallesById(@Param("id") Long id);

    @Query("SELECT b FROM Bom b JOIN FETCH b.articulo a JOIN FETCH a.unidadMedida WHERE a.id = :articuloId AND b.estado = :estado")
    Optional<Bom> findByArticuloIdAndEstado(@Param("articuloId") Long articuloId, @Param("estado") EstadoBom estado);

    @Query("SELECT b FROM Bom b JOIN FETCH b.articulo a JOIN FETCH a.unidadMedida WHERE a.id = :articuloId")
    List<Bom> findByArticuloId(@Param("articuloId") Long articuloId);

    @Query("SELECT DISTINCT b FROM Bom b JOIN FETCH b.articulo a JOIN FETCH a.unidadMedida ORDER BY b.id DESC")
    List<Bom> findAllWithArticulo();

    boolean existsByArticuloIdAndEstado(Long articuloId, EstadoBom estado);

    boolean existsByArticuloIdAndEstadoAndIdNot(Long articuloId, EstadoBom estado, Long id);
}
