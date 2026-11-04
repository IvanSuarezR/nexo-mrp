package bo.edu.uagrm.nexomrp.demand;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PedidoClienteRepository extends JpaRepository<PedidoCliente, Long> {

    @Query("""
        SELECT p FROM PedidoCliente p
          LEFT JOIN FETCH p.detalles d
          LEFT JOIN FETCH d.articulo a
          LEFT JOIN FETCH a.unidadMedida
         WHERE p.id = :id
           AND p.idEmpresa = :idEmpresa
        """)
    Optional<PedidoCliente> findConDetalleById(@Param("id") Long id, @Param("idEmpresa") Long idEmpresa);

    Optional<PedidoCliente> findByIdAndIdEmpresa(Long id, Long idEmpresa);

    long countByIdEmpresaAndCodigoPedidoStartingWith(Long idEmpresa, String prefijo);

    /**
     * Búsqueda con filtros acotada al tenant. Ningún parámetro es nulo (el servicio sustituye los
     * filtros ausentes por "todos los estados", "%" y un rango de fechas abierto) para evitar
     * parámetros nulos sin tipo en PostgreSQL.
     */
    @Query("""
        SELECT DISTINCT p FROM PedidoCliente p
          LEFT JOIN FETCH p.detalles d
          LEFT JOIN FETCH d.articulo a
          LEFT JOIN FETCH a.unidadMedida
         WHERE p.idEmpresa = :idEmpresa
           AND p.estado IN :estados
           AND LOWER(p.cliente) LIKE :cliente
           AND p.fechaComprometida BETWEEN :desde AND :hasta
         ORDER BY p.fechaComprometida ASC, p.id ASC
        """)
    List<PedidoCliente> buscar(
        @Param("idEmpresa") Long idEmpresa,
        @Param("estados") Collection<EstadoPedido> estados,
        @Param("cliente") String cliente,
        @Param("desde") LocalDate desde,
        @Param("hasta") LocalDate hasta);

    boolean existsByIdEmpresaAndCodigoPedidoIgnoreCase(Long idEmpresa, String codigoPedido);
}
