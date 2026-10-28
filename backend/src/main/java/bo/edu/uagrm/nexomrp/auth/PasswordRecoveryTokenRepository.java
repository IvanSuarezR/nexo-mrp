package bo.edu.uagrm.nexomrp.auth;

import java.time.Instant;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

public interface PasswordRecoveryTokenRepository extends JpaRepository<PasswordRecoveryToken, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM PasswordRecoveryToken t JOIN FETCH t.usuario WHERE t.idUsuario = :id")
    Optional<PasswordRecoveryToken> findLockedByIdUsuario(@Param("id") Long id);

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE PasswordRecoveryToken t SET t.consumidoEn = :ahora
            WHERE t.idUsuario = :id AND t.consumidoEn IS NULL
            """)
    int invalidar(@Param("id") Long id, @Param("ahora") Instant ahora);

    @Modifying(flushAutomatically = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Query("""
            UPDATE PasswordRecoveryToken t
            SET t.intentos = t.intentos + 1,
                t.consumidoEn = CASE WHEN t.intentos + 1 >= 5 THEN :ahora ELSE t.consumidoEn END
            WHERE t.idUsuario = :id AND t.consumidoEn IS NULL
              AND t.expiraEn > :ahora AND t.intentos < 5
            """)
    int registrarIntentoFallido(@Param("id") Long id, @Param("ahora") Instant ahora);

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE PasswordRecoveryToken t SET t.consumidoEn = :ahora
            WHERE t.idUsuario = :id AND t.consumidoEn IS NULL
              AND t.expiraEn > :ahora AND t.intentos < 5
            """)
    int consumirSiVigente(@Param("id") Long id, @Param("ahora") Instant ahora);

    @Modifying
    @Query("DELETE FROM PasswordRecoveryToken t WHERE t.expiraEn < :limite OR t.consumidoEn < :limite")
    int purgarAnterioresA(@Param("limite") Instant limite);
}
