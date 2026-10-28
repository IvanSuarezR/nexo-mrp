package bo.edu.uagrm.nexomrp.saas.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import bo.edu.uagrm.nexomrp.saas.model.ConfiguracionUiEmpresa;

@Repository
public interface ConfiguracionUiEmpresaRepository extends JpaRepository<ConfiguracionUiEmpresa, Long> {

    @Query("SELECT c FROM ConfiguracionUiEmpresa c WHERE c.empresa.id = :empresaId")
    Optional<ConfiguracionUiEmpresa> findByEmpresaId(@Param("empresaId") Long empresaId);
}
