package bo.edu.uagrm.nexomrp.auth;

import java.time.Instant;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PasswordRecoveryTokenRepository extends JpaRepository<PasswordRecoveryToken, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT t FROM PasswordRecoveryToken t JOIN FETCH t.usuario
            WHERE t.tokenHash = :tokenHash
              AND t.consumidoEn IS NULL
              AND t.expiraEn > :ahora
              AND t.usuario.activo = true
            """)
    Optional<PasswordRecoveryToken> findVigente(
            @Param("tokenHash") String tokenHash,
            @Param("ahora") Instant ahora);

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE PasswordRecoveryToken t
            SET t.consumidoEn = :ahora
            WHERE t.tokenHash = :tokenHash
              AND t.consumidoEn IS NULL
              AND t.expiraEn > :ahora
              AND t.usuario.activo = true
            """)
    int consumirSiVigente(@Param("tokenHash") String tokenHash, @Param("ahora") Instant ahora);

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE PasswordRecoveryToken t
            SET t.consumidoEn = :ahora
            WHERE t.usuario.id = :usuarioId
              AND t.consumidoEn IS NULL
            """)
    int invalidarNoConsumidos(@Param("usuarioId") Long usuarioId, @Param("ahora") Instant ahora);
}
