package bo.edu.uagrm.nexomrp.settings;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantUiConfigRepository extends JpaRepository<TenantUiConfig, Long> {

    Optional<TenantUiConfig> findByIdEmpresa(Long idEmpresa);
}