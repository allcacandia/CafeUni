package com.ca.cafe_uni.repository;

import com.ca.cafe_uni.model.DetalleMenu;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DetalleMenuRepository extends JpaRepository<DetalleMenu,Integer> {

    // Producto y tipo de menú en la misma consulta (sin esto Hibernate hace una consulta extra por cada uno)
    @EntityGraph(attributePaths = {"producto", "tipoMenu", "menuDiario"})
    List<DetalleMenu> findByMenuDiario_IdMenuAndDisponibleTrue(Integer idMenu);

    @EntityGraph(attributePaths = {"producto", "tipoMenu", "menuDiario"})
    List<DetalleMenu> findByMenuDiario_IdMenu(Integer idMenu);
    List<DetalleMenu> findByProducto_IdProducto(Integer idProducto);

}
