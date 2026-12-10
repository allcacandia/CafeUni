package com.ca.cafe_uni.repository;

import com.ca.cafe_uni.model.Producto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProductoRepository extends JpaRepository<Producto, Integer> {
    List<Producto> findByCategoria(Producto.CategoriaProducto categoria);

    List<Producto> findByCategoriaInAndPrecioIsNotNullOrderByNombreAsc(Collection<Producto.CategoriaProducto> categorias);

    Optional<Producto> findFirstByDestacadoTrueAndCategoriaInAndPrecioIsNotNullOrderByIdProductoDesc(
            Collection<Producto.CategoriaProducto> categorias);

    List<Producto> findByDestacadoTrue();

    List<Producto> findAllByOrderByCategoriaAscNombreAsc();
}
