package bo.edu.uagrm.nexomrp.compras;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ArticuloProveedorRepository extends JpaRepository<ArticuloProveedor, Long> {

    /** Artículos suministrados por un proveedor, acotado al tenant (la tabla no tiene id_empresa). */
    @Query("""
        SELECT ap FROM ArticuloProveedor ap
          JOIN FETCH ap.articulo a
          JOIN FETCH a.unidadMedida
         WHERE ap.proveedor.id = :idProveedor
           AND ap.proveedor.empresaId = :empresaId
         ORDER BY a.codigo ASC
        """)
    List<ArticuloProveedor> listarPorProveedor(
            @Param("empresaId") Long empresaId, @Param("idProveedor") Long idProveedor);

    @Query("""
        SELECT ap FROM ArticuloProveedor ap
          JOIN ap.proveedor p
          JOIN ap.articulo a
         WHERE p.id = :proveedorId
           AND p.empresaId = :empresaId
           AND a.id = :articuloId
        """)
    Optional<ArticuloProveedor> findByProveedorIdAndArticuloId(
            @Param("empresaId") Long empresaId,
            @Param("proveedorId") Long proveedorId,
            @Param("articuloId") Long articuloId);

    Optional<ArticuloProveedor> findByProveedorIdAndProveedorEmpresaIdAndId(
            Long proveedorId, Long empresaId, Long id);

    /** Proveedores predeterminados vigentes de un artículo dentro del tenant. */
    @Query("""
        SELECT ap FROM ArticuloProveedor ap
         WHERE ap.articulo.id = :idArticulo
           AND ap.proveedor.empresaId = :empresaId
           AND ap.esPredeterminado = TRUE
        """)
    List<ArticuloProveedor> predeterminadosDeArticulo(
            @Param("empresaId") Long empresaId, @Param("idArticulo") Long idArticulo);
}
