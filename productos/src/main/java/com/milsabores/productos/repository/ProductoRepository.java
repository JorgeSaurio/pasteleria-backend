package com.milsabores.productos.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.milsabores.productos.model.Producto;

import jakarta.persistence.LockModeType;

@Repository
public interface ProductoRepository extends JpaRepository<Producto, String> {

    long countByCategoria_Id(String categoriaId);

    /**
     * Bloquea las filas (SELECT ... FOR UPDATE) mientras se crea la boleta, para que dos compras
     * simultáneas no vendan el mismo stock dos veces.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Producto p where p.id in :ids")
    List<Producto> bloquearPorIds(@Param("ids") Collection<String> ids);
}
