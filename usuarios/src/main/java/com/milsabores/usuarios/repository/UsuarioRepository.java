package com.milsabores.usuarios.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.milsabores.usuarios.model.Rol;
import com.milsabores.usuarios.model.Usuario;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, String> {

    Optional<Usuario> findByEmailIgnoreCase(String email);

    /** Correo ocupado por otro usuario distinto al indicado (para crear se pasa el RUN nuevo). */
    boolean existsByEmailIgnoreCaseAndRunNot(String email, String run);

    long countByRol(Rol rol);
}
