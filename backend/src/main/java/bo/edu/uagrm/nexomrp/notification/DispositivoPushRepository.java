package bo.edu.uagrm.nexomrp.notification;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface DispositivoPushRepository extends JpaRepository<DispositivoPush, Long> {

    Optional<DispositivoPush> findByToken(String token);

    List<DispositivoPush> findByIdUsuarioIn(Collection<Long> idsUsuario);

    long countByIdUsuario(Long idUsuario);

    @Transactional
    @Modifying
    @Query("DELETE FROM DispositivoPush d WHERE d.token = :token AND d.idUsuario = :idUsuario")
    int quitar(@Param("token") String token, @Param("idUsuario") Long idUsuario);

    @Transactional
    @Modifying
    @Query("DELETE FROM DispositivoPush d WHERE d.token IN :tokens")
    int quitarTokens(@Param("tokens") Collection<String> tokens);
}
