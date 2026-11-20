package bo.edu.uagrm.nexomrp.compras.orden;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecepcionCompraRepository extends JpaRepository<RecepcionCompra, Long> {

    @Query("""
        SELECT DISTINCT r FROM RecepcionCompra r JOIN FETCH r.almacen
          LEFT JOIN FETCH r.lineas rl LEFT JOIN FETCH rl.lineaOrden lo LEFT JOIN FETCH lo.articulo
         WHERE r.orden.id = :ordenId ORDER BY r.fecha, r.id
        """)
    List<RecepcionCompra> deOrden(@Param("ordenId") Long ordenId);

    /** HU-29: todas las recepciones con su orden y proveedor, para evaluar cumplimiento. */
    @Query("""
        SELECT DISTINCT r FROM RecepcionCompra r JOIN FETCH r.orden o JOIN FETCH o.proveedor
          LEFT JOIN FETCH r.lineas
        """)
    List<RecepcionCompra> todasConOrden();

    long countByCodigoStartingWith(String prefijo);

    boolean existsByCodigo(String codigo);
}
