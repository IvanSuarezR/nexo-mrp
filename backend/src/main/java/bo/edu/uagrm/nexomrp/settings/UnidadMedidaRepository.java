package bo.edu.uagrm.nexomrp.settings;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UnidadMedidaRepository extends JpaRepository<UnidadMedida, Long> {
    boolean existsByNombreIgnoreCase(String nombre);
    boolean existsBySimboloIgnoreCase(String simbolo);
    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);
    boolean existsBySimboloIgnoreCaseAndIdNot(String simbolo, Long id);
}
