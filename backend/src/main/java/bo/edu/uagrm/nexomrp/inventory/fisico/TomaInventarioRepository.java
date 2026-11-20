package bo.edu.uagrm.nexomrp.inventory.fisico;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TomaInventarioRepository extends JpaRepository<TomaInventario, Long> {

    @Query("SELECT t FROM TomaInventario t JOIN FETCH t.almacen ORDER BY t.fechaApertura DESC, t.id DESC")
    List<TomaInventario> listarTodas();

    @Query("""
        SELECT DISTINCT t FROM TomaInventario t JOIN FETCH t.almacen
          LEFT JOIN FETCH t.lineas l LEFT JOIN FETCH l.articulo a LEFT JOIN FETCH a.unidadMedida
         WHERE t.id = :id
        """)
    Optional<TomaInventario> buscar(@Param("id") Long id);

    boolean existsByAlmacenIdAndEstado(Long almacenId, TomaInventario.Estado estado);

    long countByCodigoStartingWith(String prefijo);

    boolean existsByCodigo(String codigo);
}
