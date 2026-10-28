package bo.edu.uagrm.nexomrp.compras;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface OrdenCompraRepository extends JpaRepository<OrdenCompra, Long> {

    boolean existsByIdEmpresaAndCodigoIgnoreCase(Long idEmpresa, String codigo);

    Page<OrdenCompra> findByEstadoInOrderByCreadaEnDesc(
            List<EstadoOrdenCompra> estados, Pageable pageable);

    Page<OrdenCompra> findAllByOrderByCreadaEnDesc(Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from OrdenCompra o join fetch o.proveedor where o.id = :id")
    Optional<OrdenCompra> buscarParaRecepcion(@Param("id") Long id);
}
