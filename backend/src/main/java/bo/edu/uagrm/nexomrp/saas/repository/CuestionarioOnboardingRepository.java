package bo.edu.uagrm.nexomrp.saas.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import bo.edu.uagrm.nexomrp.saas.model.CuestionarioOnboarding;

@Repository
public interface CuestionarioOnboardingRepository extends JpaRepository<CuestionarioOnboarding, Long> {

    Optional<CuestionarioOnboarding> findByIdEmpresa(Long idEmpresa);

    boolean existsByIdEmpresa(Long idEmpresa);
}
