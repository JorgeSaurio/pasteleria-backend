package com.milsabores.usuarios.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.milsabores.usuarios.model.RefreshToken;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /**
     * Revoca un token de forma atómica SOLO si sigue vigente (no revocado). Devuelve 1 si esta
     * petición ganó la carrera de rotación, 0 si otro la ganó o ya estaba revocado. Evita el TOCTOU
     * entre comprobar y marcar (M4).
     */
    @Modifying
    @Query("update RefreshToken t set t.revocado = true where t.id = :id and t.revocado = false")
    int revocarSiVigente(@Param("id") Long id);

    @Modifying
    @Query("update RefreshToken t set t.revocado = true where t.usuario.run = :run and t.revocado = false")
    int revocarTodos(@Param("run") String run);

    @Modifying
    @Query("delete from RefreshToken t where t.usuario.run = :run")
    int eliminarDeUsuario(@Param("run") String run);
}
