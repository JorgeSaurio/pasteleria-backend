package com.milsabores.productos.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.milsabores.productos.model.Boleta;
import com.milsabores.productos.model.EstadoBoleta;

@Repository
public interface BoletaRepository extends JpaRepository<Boleta, Long> {

    Optional<Boleta> findByCodigo(String codigo);

    /** Filtros opcionales: si un parámetro llega nulo, no se aplica. */
    @Query("""
            select b from Boleta b
            where (:estado is null or b.estado = :estado)
              and (:run is null or b.runCliente = :run)
            """)
    Page<Boleta> buscar(@Param("estado") EstadoBoleta estado, @Param("run") String run, Pageable pageable);
}
