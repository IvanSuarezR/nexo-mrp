package bo.edu.uagrm.nexomrp.demand;

import org.springframework.data.jpa.repository.JpaRepository;

/** Las consultas con filtros se agregan en Sp2-02 (CRUD de pedidos). */
public interface PedidoClienteRepository extends JpaRepository<PedidoCliente, Long> {
}
