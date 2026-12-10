package com.ca.cafe_uni.repository;

import com.ca.cafe_uni.model.Pedido;
import com.ca.cafe_uni.model.PedidoItem;
import com.ca.cafe_uni.model.Producto;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface PedidoItemRepository extends JpaRepository<PedidoItem, Integer> {

    /** [nombre, cantidad total] de los productos más pedidos en el rango, sin contar cancelados. */
    @Query("SELECT i.nombre, SUM(i.cantidad) FROM PedidoItem i " +
            "WHERE i.pedido.fechaCreacion BETWEEN :inicio AND :fin AND i.pedido.estado <> :excluido " +
            "GROUP BY i.nombre ORDER BY SUM(i.cantidad) DESC")
    List<Object[]> masPedidos(@Param("inicio") LocalDateTime inicio,
                              @Param("fin") LocalDateTime fin,
                              @Param("excluido") Pedido.EstadoPedido excluido,
                              Pageable pageable);

    /** Ids de los productos de esas categorías más pedidos desde una fecha, de más a menos. */
    @Query("SELECT i.producto.idProducto FROM PedidoItem i " +
            "WHERE i.producto IS NOT NULL AND i.producto.categoria IN :categorias " +
            "AND i.pedido.fechaCreacion >= :desde AND i.pedido.estado <> :excluido " +
            "GROUP BY i.producto.idProducto ORDER BY SUM(i.cantidad) DESC")
    List<Integer> idsMasPedidos(@Param("categorias") Collection<Producto.CategoriaProducto> categorias,
                                @Param("desde") LocalDateTime desde,
                                @Param("excluido") Pedido.EstadoPedido excluido,
                                Pageable pageable);

    /** Al borrar un producto, los pedidos antiguos conservan su copia pero pierden el enlace. */
    @Modifying
    @Query("UPDATE PedidoItem i SET i.producto = null WHERE i.producto.idProducto = :idProducto")
    int desvincularProducto(@Param("idProducto") Integer idProducto);
}
