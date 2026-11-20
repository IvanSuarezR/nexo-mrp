package bo.edu.uagrm.nexomrp.compras.orden;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrdenCompraRepository extends JpaRepository<OrdenCompra, Long> {

    @Query("""
        SELECT DISTINCT o FROM OrdenCompra o JOIN FETCH o.proveedor
          LEFT JOIN FETCH o.lineas l LEFT JOIN FETCH l.articulo a LEFT JOIN FETCH a.unidadMedida
         ORDER BY o.fechaEmision DESC, o.id DESC
        """)
    List<OrdenCompra> listarTodas();

    @Query("""
        SELECT o FROM OrdenCompra o JOIN FETCH o.proveedor
          LEFT JOIN FETCH o.lineas l LEFT JOIN FETCH l.articulo a LEFT JOIN FETCH a.unidadMedida
         WHERE o.id = :id
        """)
    Optional<OrdenCompra> buscar(@Param("id") Long id);

    long countByCodigoStartingWith(String prefijo);

    boolean existsByCodigo(String codigo);

    @Query("""
        SELECT l.ordenPlanificadaId FROM OrdenCompraLinea l
         WHERE l.ordenPlanificadaId IN :ids AND l.orden.estado <> bo.edu.uagrm.nexomrp.compras.orden.EstadoOrdenCompra.CANCELADA
        """)
    List<Long> planificadasConvertidas(@Param("ids") Collection<Long> ids);
}
