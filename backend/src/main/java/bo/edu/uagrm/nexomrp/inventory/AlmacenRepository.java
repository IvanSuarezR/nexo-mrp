package bo.edu.uagrm.nexomrp.inventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AlmacenRepository extends JpaRepository<Almacen, Long> {
    boolean existsByNombreIgnoreCase(String nombre);
    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);

    /** Conteo sin el filtro de tenant, para la consola del Super Admin. */
    @Query(value = "SELECT COUNT(*) FROM almacen WHERE id_empresa = :empresaId", nativeQuery = true)
    long countGlobalByEmpresaId(@Param("empresaId") Long empresaId);
}
