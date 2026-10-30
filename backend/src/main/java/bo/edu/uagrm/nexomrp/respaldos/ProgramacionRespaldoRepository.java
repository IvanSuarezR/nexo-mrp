package bo.edu.uagrm.nexomrp.respaldos;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProgramacionRespaldoRepository extends JpaRepository<ProgramacionRespaldo, Long> {

    List<ProgramacionRespaldo> findByActivoTrue();
}
