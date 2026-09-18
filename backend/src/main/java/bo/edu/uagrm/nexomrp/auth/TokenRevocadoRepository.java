package bo.edu.uagrm.nexomrp.auth;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TokenRevocadoRepository extends JpaRepository<TokenRevocado, String> {
}
